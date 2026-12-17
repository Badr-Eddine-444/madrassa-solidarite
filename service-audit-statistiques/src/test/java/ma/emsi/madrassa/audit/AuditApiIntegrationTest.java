package ma.emsi.madrassa.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import ma.emsi.madrassa.audit.repository.EvenementAuditRepository;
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
 * Ingestion idempotente des événements d'audit (RM-12) et consultation admin
 * filtrée/paginée. Migrations V1–V2 validées sur base vierge (validate).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class AuditApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EvenementAuditRepository repository;

    @Test
    void ingestionDeuxFoisMemeId_unSeulEvenement() throws Exception {
        UUID eventId = UUID.randomUUID();
        String body =
                """
                {"id":"%s","sourceService":"service-dons-distribution",
                 "acteurId":"%s","action":"DON_PROPOSE","cibleType":"DON",
                 "cibleId":"%s","details":"categorie=CAHIERS,quantite=20",
                 "horodatage":"2026-12-14T10:30:00Z"}
                """
                        .formatted(eventId, UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(
                        post("/internal/audit/evenements")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(eventId.toString()));

        // Ré-envoi du même événement (reprise après échec réseau) : idempotent.
        mockMvc.perform(
                        post("/internal/audit/evenements")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated());

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void consultationReserveeAdmin() throws Exception {
        UUID eventId = UUID.randomUUID();
        String body =
                """
                {"id":"%s","sourceService":"service-besoins",
                 "action":"BESOIN_PUBLIE","cibleType":"BESOIN","cibleId":"%s",
                 "horodatage":"2026-12-14T11:00:00Z"}
                """
                        .formatted(eventId, UUID.randomUUID());

        mockMvc.perform(
                        post("/internal/audit/evenements")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(
                        get("/api/v1/audit/evenements")
                                .header("X-User-Roles", "DONATEUR"))
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        get("/api/v1/audit/evenements")
                                .header("X-User-Roles", "ADMIN")
                                .param("action", "BESOIN_PUBLIE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.contenu[0].action").value("BESOIN_PUBLIE"));
    }
}
