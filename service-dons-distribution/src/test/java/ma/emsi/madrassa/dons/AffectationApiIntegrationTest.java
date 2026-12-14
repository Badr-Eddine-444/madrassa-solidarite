package ma.emsi.madrassa.dons;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Scénario nominal bout-en-bout (§7.1 étapes 3–7) : don de 20 cahiers →
 * affectation de 15 par le coordinateur → acceptation (15) par le
 * représentant. Le service-besoins de Badr est remplacé par un faux HTTP
 * local qui rejoue le contrat interne (quantité 30, CAHIERS/piece, structure S).
 * Vérifie aussi la couverture interne et la cascade d'annulation (§7.2).
 */
@SpringBootTest(
        properties = {
            "app.audit.base-url=http://localhost:18084",
            "app.besoins.base-url=http://localhost:18082"
        })
@AutoConfigureMockMvc
@Testcontainers
class AffectationApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    static final UUID STRUCTURE_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    static final UUID BESOIN_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    static HttpServer fauxBesoins;
    static final List<String> requetesRecues = new ArrayList<>();

    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mockMvc;

    @org.springframework.boot.test.context.TestConfiguration
    static class ConfigBesoins {

        @Bean
        @Primary
        ma.emsi.madrassa.dons.client.BesoinsClient besoinsClient() {
            return new ma.emsi.madrassa.dons.client.BesoinsClient(
                    "http://localhost:" + fauxBesoins.getAddress().getPort());
        }
    }

    @BeforeAll
    static void demarrerFauxBesoins() throws Exception {
        fauxBesoins = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fauxBesoins.createContext(
                "/internal/v1/besoins/",
                exchange -> {
                    String path = exchange.getRequestURI().getPath();
                    requetesRecues.add(path);
                    String id = path.substring(path.lastIndexOf('/') + 1);
                    String body;
                    int code;
                    if (BESOIN_ID.toString().equals(id)) {
                        code = 200;
                        body = """
                                {"id":"%s","structureId":"%s","categorieCode":"CAHIERS",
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
        fauxBesoins.start();
    }

    @AfterAll
    static void arreterFauxBesoins() {
        if (fauxBesoins != null) {
            fauxBesoins.stop(0);
        }
    }

    @org.junit.jupiter.api.BeforeEach
    void nettoyer(@Autowired javax.sql.DataSource dataSource) {
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.update("delete from affectation");
        jdbc.update("delete from don");
        requetesRecues.clear();
        this.jdbc = jdbc;
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder enTete(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
            UUID utilisateur,
            String roles,
            UUID structure) {
        req.header("X-Utilisateur-Id", utilisateur);
        req.header("X-Utilisateur-Roles", roles);
        if (structure != null) {
            req.header("X-Structure-Id", structure);
        }
        return req;
    }

    private String creerDon(UUID donateurId, int quantite) throws Exception {
        String json =
                mockMvc.perform(
                                enTete(
                                        post("/api/v1/dons")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(
                                                        """
                                                        {"categorieCode":"CAHIERS","quantiteProposee":%d,
                                                         "unite":"piece","etatDescriptif":"Neufs"}
                                                        """
                                                                .formatted(quantite)),
                                        donateurId,
                                        "DONATEUR",
                                        null))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        return json.substring(json.indexOf("\"id\":\"") + 6, json.indexOf('"', json.indexOf("\"id\":\"") + 6));
    }

    @Test
    void scenarioNominal_donAffectationDecisionCouverture() throws Exception {
        UUID donateurId = UUID.randomUUID();
        UUID coordinateurId = UUID.randomUUID();
        UUID representantId = UUID.randomUUID();

        String donId = creerDon(donateurId, 20);

        // Coordinateur : affectation de 15 unités (§7.1 étape 5)
        String affectationJson =
                mockMvc.perform(
                                enTete(
                                        post("/api/v1/affectations")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(
                                                        """
                                                        {"donId":"%s","besoinId":"%s","quantite":15}
                                                        """
                                                                .formatted(donId, BESOIN_ID)),
                                        coordinateurId,
                                        "COORDINATEUR",
                                        null))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.structureId").value(STRUCTURE_ID.toString()))
                        .andExpect(jsonPath("$.decision").value("EN_ATTENTE"))
                        .andExpect(jsonPath("$.statut").value("PROPOSEE"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String affectationId =
                affectationJson.substring(
                        affectationJson.indexOf("\"id\":\"") + 6,
                        affectationJson.indexOf('"', affectationJson.indexOf("\"id\":\"") + 6));

        // Le compteurs du don sont recalculés : affectée=15, statut global partiellement affecté
        mockMvc.perform(
                        enTete(
                                get("/api/v1/dons/mes-dons").param("page", "0").param("taille", "5"),
                                donateurId,
                                "DONATEUR",
                                null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contenu[0].quantiteAffectee").value(15))
                .andExpect(jsonPath("$.contenu[0].soldeDisponible").value(5))
                .andExpect(jsonPath("$.contenu[0].statut").value("PARTIELLEMENT_AFFECTE"));

        // Représentant d'une AUTRE structure : refusé (RM-04)
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/decision")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"decision\":\"ACCEPTEE\"}"),
                                UUID.randomUUID(),
                                "REPRESENTANT",
                                UUID.randomUUID()))
                .andExpect(status().isForbidden());

        // Représentant destinataire : acceptation totale des 15 (§7.1 étapes 4-5)
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/decision")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"decision\":\"ACCEPTEE\"}"),
                                representantId,
                                "REPRESENTANT",
                                STRUCTURE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("ACCEPTEE"))
                .andExpect(jsonPath("$.quantiteAcceptee").value(15))
                .andExpect(jsonPath("$.statut").value("ACCEPTEE"));

        // Couverture interne pour Badr (guide global §9)
        mockMvc.perform(get("/internal/v1/couvertures").param("besoinIds", BESOIN_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantiteAccepteeTotale").value(15));

        // Seconde décision : conflit (RM-09)
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/decision")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"decision\":\"REFUSEE\",\"motif\":\"trop tard\"}"),
                                representantId,
                                "REPRESENTANT",
                                STRUCTURE_ID))
                .andExpect(status().isConflict());
    }

    @Test
    void accepterPartiellement_puisCascadeAnnulationDon() throws Exception {
        UUID donateurId = UUID.randomUUID();
        UUID coordinateurId = UUID.randomUUID();
        UUID representantId = UUID.randomUUID();

        String donId = creerDon(donateurId, 20);

        String affectationJson =
                mockMvc.perform(
                                enTete(
                                        post("/api/v1/affectations")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content(
                                                        """
                                                        {"donId":"%s","besoinId":"%s","quantite":20}
                                                        """
                                                                .formatted(donId, BESOIN_ID)),
                                        coordinateurId,
                                        "COORDINATEUR",
                                        null))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String affectationId =
                affectationJson.substring(
                        affectationJson.indexOf("\"id\":\"") + 6,
                        affectationJson.indexOf('"', affectationJson.indexOf("\"id\":\"") + 6));

        // Acceptation partielle : 12 sur 20 (RM-04), le solde du don reste disponible
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations/" + affectationId + "/decision")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                "{\"decision\":\"PARTIELLEMENT_ACCEPTEE\",\"quantiteAcceptee\":12}"),
                                representantId,
                                "REPRESENTANT",
                                STRUCTURE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("PARTIELLEMENT_ACCEPTEE"))
                .andExpect(jsonPath("$.quantiteAcceptee").value(12));

        // Annulation du don par le propriétaire (§7.2) : l'affectation acceptée
        // est annulée en cascade, les quantités restent tracées en base.
        mockMvc.perform(
                        enTete(
                                post("/api/v1/dons/" + donId + "/annulation")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("{\"motif\":\"Donateur indisponible\"}"),
                                donateurId,
                                "DONATEUR",
                                null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"));

        Integer lignesAnnulees =
                jdbc.queryForObject(
                        "select count(*) from affectation where id = ? and statut = 'ANNULEE'",
                        Integer.class,
                        UUID.fromString(affectationId));
        org.assertj.core.api.Assertions.assertThat(lignesAnnulees).isEqualTo(1);

        // Plus aucune affectation à décider pour la structure
        mockMvc.perform(
                        enTete(get("/api/v1/affectations/a-decider"), representantId, "REPRESENTANT", STRUCTURE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void depassementSoldeOuResidual_refuse409() throws Exception {
        UUID donateurId = UUID.randomUUID();
        UUID coordinateurId = UUID.randomUUID();

        String donId = creerDon(donateurId, 20);

        // Quantité > solde du don (20) → 409 QUANTITE_DEPASSE
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"donId":"%s","besoinId":"%s","quantite":25}
                                                """
                                                        .formatted(donId, BESOIN_ID)),
                                coordinateurId,
                                "COORDINATEUR",
                                null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("QUANTITE_DEPASSE"));

        // Besoin inexistant → 404 du client interne
        mockMvc.perform(
                        enTete(
                                post("/api/v1/affectations")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                """
                                                {"donId":"%s","besoinId":"%s","quantite":5}
                                                """
                                                        .formatted(donId, UUID.randomUUID())),
                                coordinateurId,
                                "COORDINATEUR",
                                null))
                .andExpect(status().isNotFound());
    }
}
