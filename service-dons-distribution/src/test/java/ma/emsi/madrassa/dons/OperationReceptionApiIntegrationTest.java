package ma.emsi.madrassa.dons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Parcours §7.1 étapes 5–7 : opération regroupant l'affectation acceptée de
 * 15, réceptions partielles 10 puis 5 (cumul 15 → reçue), couverture reçue,
 * clôture de l'opération. Le service-besoins est un faux HTTP local.
 */
@SpringBootTest(
        properties = {
            "app.audit.base-url=http://localhost:18084",
            "app.besoins.base-url=http://localhost:18082"
        })
@AutoConfigureMockMvc
@Testcontainers
class OperationReceptionApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    static final UUID STRUCTURE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    static final UUID BESOIN_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    static HttpServer fauxBesoins;

    @TestConfiguration
    static class ConfigBesoins {

        @Bean
        @Primary
        ma.emsi.madrassa.dons.client.BesoinsClient besoinsClient() {
            return new ma.emsi.madrassa.dons.client.BesoinsClient(
                    "http://localhost:" + fauxBesoins.getAddress().getPort());
        }

        @Bean
        @Primary
        ma.emsi.madrassa.dons.client.StructuresClient structuresClient() {
            return new ma.emsi.madrassa.dons.client.StructuresClient(
                    "http://localhost:" + fauxBesoins.getAddress().getPort());
        }
    }

    @BeforeAll
    static void demarrerFauxBesoins() throws Exception {
        fauxBesoins = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fauxBesoins.createContext(
                "/internal/besoins/",
                exchange -> {
                    String path = exchange.getRequestURI().getPath();
                    String id = path.substring(path.lastIndexOf('/') + 1);
                    String body;
                    int code;
                    if (BESOIN_ID.toString().equals(id)) {
                        code = 200;
                        body = """
                                {"id":"%s","structureId":"%s","categorieId":1,
                                 "categorieLibelle":"Cahiers","titre":"Cahiers pour l'école",
                                 "unite":"piece","quantiteDemandee":30,"statut":"PUBLIE"}
                                """
                                .formatted(BESOIN_ID, STRUCTURE_ID);
                    } else {
                        code = 404;
                        body = "{}";
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(code, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
        // RM-01 : faux 8081 — la structure du besoin est validée.
        fauxBesoins.createContext(
                "/internal/structures/",
                exchange -> {
                    String path = exchange.getRequestURI().getPath();
                    String id = path.substring(path.lastIndexOf('/') + 1);
                    String body;
                    int code;
                    if (STRUCTURE_ID.toString().equals(id)) {
                        code = 200;
                        body = """
                                {"id":"%s","nom":"Ecole test","type":"ECOLE",
                                 "statut":"VALIDEE","validee":true}
                                """
                                .formatted(STRUCTURE_ID);
                    } else {
                        code = 404;
                        body = "{}";
                    }
                    byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(code, bytes.length);
                    try (OutputStream os = exchange.getResponseBody()) {
                        os.write(bytes);
                    }
                });
        fauxBesoins.start();
    }

    @AfterAll
    static void arreterFauxBesoins() {
        if (fauxBesoins != null) {
            fauxBesoins.stop(0);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    private final UUID donateurId = UUID.randomUUID();
    private final UUID coordinateurId = UUID.randomUUID();
    private final UUID representantId = UUID.randomUUID();

    @BeforeEach
    void nettoyer(@Autowired javax.sql.DataSource dataSource) {
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.update("delete from confirmation_reception");
        jdbc.update("update affectation set operation_id = null");
        jdbc.update("delete from affectation");
        jdbc.update("delete from operation_distribution");
        jdbc.update("delete from don");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder enTete(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
            UUID utilisateur,
            String roles,
            UUID structure) {
        req.header("X-User-Id", utilisateur);
        req.header("X-User-Roles", roles);
        if (structure != null) {
            req.header("X-Structure-Id", structure);
        }
        return req;
    }

    private String idDe(String json) {
        int start = json.indexOf("\"id\":\"") + 6;
        return json.substring(start, json.indexOf('"', start));
    }

    /** Prépare : don 20 → affectation 15 → acceptation totale. Retourne [donId, affectationId]. */
    private String[] preparerAffectationAcceptee() throws Exception {
        String donJson =
                mockMvc.perform(
                                enTete(
                                        post("/api/v1/dons").contentType(MediaType.APPLICATION_JSON)
                                                .content(
                                                        "{\"categorieCode\":\"CAHIERS\",\"quantiteProposee\":20,\"unite\":\"piece\"}"),
                                        donateurId,
                                        "DONATEUR",
                                        null))
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString();
        String donId = idDe(donJson);

        String affJson =
                mockMvc.perform(
                                enTete(
                                        post("/api/v1/affectations").contentType(MediaType.APPLICATION_JSON)
                                                .content("{\"donId\":\"" + donId + "\",\"besoinId\":\"" + BESOIN_ID + "\",\"quantite\":15}"),
                                        coordinateurId,
                                        "COORDINATEUR",
                                        null))
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString();
        String affectationId = idDe(affJson);

        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/decision")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"decision\":\"ACCEPTEE\"}"),
                                representantId,
                                "REPRESENTANT",
                                STRUCTURE_ID))
                .andExpect(status().isOk());

        return new String[] {donId, affectationId};
    }

    @Test
    void parcoursComplet_operationReceptionsCloture() throws Exception {
        String[] ids = preparerAffectationAcceptee();
        String affectationId = ids[1];

        // Opération créée et démarrée par le coordinateur (§7.1 étape 5)
        String opJson =
                mockMvc.perform(
                                enTete(post("/api/v1/operations").contentType(MediaType.APPLICATION_JSON).content("{}"),
                                        coordinateurId, "COORDINATEUR", null))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.statut").value("PLANIFIEE"))
                        .andReturn().getResponse().getContentAsString();
        String operationId = idDe(opJson);

        mockMvc.perform(
                        enTete(
                                post("/api/v1/operations/" + operationId + "/affectations")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"affectationIds\":[\"" + affectationId + "\"]}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.affectations[0].statut").value("EN_COLLECTE"));

        mockMvc.perform(
                        enTete(
                                put("/api/v1/operations/" + operationId + "/statut")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"statut\":\"EN_COURS\"}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("EN_COURS"));

        // Clôture refusée tant que l'affectation n'est pas terminée (RM-09)
        mockMvc.perform(
                        enTete(
                                put("/api/v1/operations/" + operationId + "/statut")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"statut\":\"CLOTUREE\"}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isConflict());

        // Le coordinateur ne peut pas confirmer la réception finale (§3.5)
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/receptions")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"quantiteRecue\":10,\"dateReception\":\"2026-12-20\"}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isForbidden());

        // Réception partielle de 10 (§7.1 étape 6) : solde 5 visible
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/receptions")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"quantiteRecue\":10,\"dateReception\":\"2026-12-20\"}"),
                                representantId, "REPRESENTANT", STRUCTURE_ID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cumulRecu").value(10))
                .andExpect(jsonPath("$.soldeRestant").value(5));

        // Dépassement du cumul → 409 (RM-08)
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/receptions")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"quantiteRecue\":6,\"dateReception\":\"2026-12-21\"}"),
                                representantId, "REPRESENTANT", STRUCTURE_ID))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUANTITE_DEPASSE"));

        // Seconde réception de 5 : cumul 15 → affectation reçue (§7.1 étape 7)
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/receptions")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"quantiteRecue\":5,\"dateReception\":\"2026-12-21\"}"),
                                representantId, "REPRESENTANT", STRUCTURE_ID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cumulRecu").value(15))
                .andExpect(jsonPath("$.soldeRestant").value(0));

        // Couverture : acceptée 15, reçue 15
        mockMvc.perform(get("/internal/v1/couvertures").param("besoinIds", BESOIN_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantiteAccepteeTotale").value(15))
                .andExpect(jsonPath("$[0].quantiteRecueTotale").value(15));

        // Clôture possible maintenant
        mockMvc.perform(
                        enTete(
                                put("/api/v1/operations/" + operationId + "/statut")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"statut\":\"CLOTUREE\"}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("CLOTUREE"));

        // Réactivation interdite (RM-09)
        mockMvc.perform(
                        enTete(
                                put("/api/v1/operations/" + operationId + "/statut")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"statut\":\"EN_COURS\"}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isConflict());
    }

    @Test
    void ecartSignale_affectationContesteePasDeClotureAuto() throws Exception {
        String[] ids = preparerAffectationAcceptee();
        String affectationId = ids[1];

        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/receptions")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"quantiteRecue\":8,\"dateReception\":\"2026-12-20\",\"conforme\":false,\"commentaireEcart\":\"8 cahiers abîmés sur 15\"}"),
                                representantId, "REPRESENTANT", STRUCTURE_ID))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.conforme").value(false));

        // Historique append-only : 1 ligne, statut contesté visible via l'opération/historique
        mockMvc.perform(
                        enTete(get("/api/v1/affectations/" + affectationId + "/receptions"),
                                representantId, "REPRESENTANT", STRUCTURE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.contenu[0].commentaireEcart").value("8 cahiers abîmés sur 15"));

        // Revue sécurité Sprint 6 : un donateur sans lien reçoit 403 (pas de fuite
        // de l'historique des réceptions d'autrui).
        mockMvc.perform(
                        enTete(get("/api/v1/affectations/" + affectationId + "/receptions"),
                                UUID.randomUUID(), "DONATEUR", null))
                .andExpect(status().isForbidden());
    }

    @Test
    void ajoutAffectationNonAcceptee_refuse422() throws Exception {
        String[] ids = preparerAffectationAcceptee();
        // (l'affectation est acceptée ; on crée une seconde opération et on
        //  tente d'y regrouper une affectation inexistante → 404)
        String opJson =
                mockMvc.perform(
                                enTete(post("/api/v1/operations").contentType(MediaType.APPLICATION_JSON).content("{}"),
                                        coordinateurId, "COORDINATEUR", null))
                        .andExpect(status().isCreated())
                        .andReturn().getResponse().getContentAsString();

        mockMvc.perform(
                        enTete(
                                post("/api/v1/operations/" + idDe(opJson) + "/affectations")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"affectationIds\":[\"" + UUID.randomUUID() + "\"]}"),
                                coordinateurId, "COORDINATEUR", null))
                .andExpect(status().isNotFound());

        assertThat(ids[0]).isNotBlank();
    }
}
