package ma.emsi.madrassa.dons;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Parcours d'intégration : migrations Flyway V1–V3 sur base vierge, création
 * de don, suivi, annulation, liste des offres non ciblées (§7.2, RM-03/09/12).
 * L'URL du service d'audit pointe volontairement vers un port mort : l'envoi
 * d'audit est non bloquant et ne doit pas faire échouer l'action métier.
 */
@SpringBootTest(
        properties = {
            "app.audit.base-url=http://localhost:18084",
            "app.besoins.base-url=http://localhost:18082"
        })
@AutoConfigureMockMvc
@Testcontainers
class DonApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private MockMvc mockMvc;

    private final UUID donateurId = UUID.randomUUID();

    @Test
    void parcoursComplet_creationSuiviAnnulation() throws Exception {
        String donId =
                mockMvc.perform(
                                post("/api/v1/dons")
                                        .header("X-Utilisateur-Id", donateurId)
                                        .header("X-Utilisateur-Roles", "DONATEUR")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content("""
                                                {"categorieCode":"CAHIERS","quantiteProposee":20,
                                                 "unite":"piece","etatDescriptif":"Neufs"}
                                                """))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.statut").value("PROPOSE"))
                        .andExpect(jsonPath("$.soldeDisponible").value(20))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        String id = extractId(donId);

        mockMvc.perform(
                        get("/api/v1/dons/mes-dons")
                                .header("X-Utilisateur-Id", donateurId)
                                .header("X-Utilisateur-Roles", "DONATEUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.contenu[0].id").value(id));

        mockMvc.perform(
                        get("/api/v1/dons/non-cibles")
                                .header("X-Utilisateur-Id", UUID.randomUUID())
                                .header("X-Utilisateur-Roles", "COORDINATEUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.contenu[0].id").value(id));

        mockMvc.perform(
                        post("/api/v1/dons/" + id + "/annulation")
                                .header("X-Utilisateur-Id", UUID.randomUUID())
                                .header("X-Utilisateur-Roles", "DONATEUR")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"motif\":\"Plus disponible\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        post("/api/v1/dons/" + id + "/annulation")
                                .header("X-Utilisateur-Id", donateurId)
                                .header("X-Utilisateur-Roles", "DONATEUR")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"motif\":\"Plus disponible\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("ANNULE"))
                .andExpect(jsonPath("$.motifAnnulation").value("Plus disponible"));

        // Double annulation : conflit métier, pas de réactivation silencieuse (RM-09)
        mockMvc.perform(
                        post("/api/v1/dons/" + id + "/annulation")
                                .header("X-Utilisateur-Id", donateurId)
                                .header("X-Utilisateur-Roles", "DONATEUR")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"motif\":\"Encore\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void donCibleAvecBesoinsInjoignable_refuse503() throws Exception {
        mockMvc.perform(
                        post("/api/v1/dons")
                                .header("X-Utilisateur-Id", donateurId)
                                .header("X-Utilisateur-Roles", "DONATEUR")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {"categorieCode":"CAHIERS","quantiteProposee":5,
                                         "unite":"piece","besoinCibleId":"%s"}
                                        """
                                        .formatted(UUID.randomUUID())))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void sansIdentite_refuse401() throws Exception {
        mockMvc.perform(get("/api/v1/dons/mes-dons")).andExpect(status().isUnauthorized());
    }

    private String extractId(String json) {
        int start = json.indexOf("\"id\":\"") + 6;
        int end = json.indexOf('"', start);
        return json.substring(start, end);
    }
}
