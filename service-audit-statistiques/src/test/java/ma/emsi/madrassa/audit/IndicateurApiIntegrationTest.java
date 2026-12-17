package ma.emsi.madrassa.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import ma.emsi.madrassa.audit.entity.EvenementAudit;
import ma.emsi.madrassa.audit.repository.EvenementAuditRepository;
import ma.emsi.madrassa.audit.repository.IndicateurAgregatRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Indicateurs publics F9 (référentiel §7.3) : recalcul depuis le journal,
 * upsert idempotent (aucune ligne dupliquée par recalcul), lecture publique
 * sans donnée personnelle.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class IndicateurApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EvenementAuditRepository evenements;

    @Autowired
    private IndicateurAgregatRepository indicateurs;

    @Test
    void recalculDepuisJournal_upsertIdempotent_lecturePublique() throws Exception {
        // Deux réceptions confirmées (journal d'audit, format ReceptionService).
        evenements.save(EvenementAudit.builder()
                .id(UUID.randomUUID())
                .sourceService("service-dons-distribution")
                .acteurId(UUID.randomUUID())
                .action("RECEPTION_CONFIRMEE")
                .cibleType("AFFECTATION")
                .cibleId(UUID.randomUUID().toString())
                .details("quantiteRecue=10,cumul=10,soldeRestant=0,conforme=true")
                .horodatage(java.time.Instant.now())
                .build());
        evenements.save(EvenementAudit.builder()
                .id(UUID.randomUUID())
                .sourceService("service-dons-distribution")
                .acteurId(UUID.randomUUID())
                .action("RECEPTION_CONFIRMEE")
                .cibleType("AFFECTATION")
                .cibleId(UUID.randomUUID().toString())
                .details("quantiteRecue=5,cumul=15,soldeRestant=5,conforme=true")
                .horodatage(java.time.Instant.now())
                .build());

        // Recalcul interne (déclenché par le service dons après réception).
        mockMvc.perform(post("/internal/audit/indicateurs/recalculer"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignesRecalculees").value(org.hamcrest.Matchers.greaterThan(0)));

        // Lecture publique : total général = 15, aucune donnée personnelle.
        mockMvc.perform(get("/api/v1/audit/indicateurs").param("cle", "QUANTITES_RECUES"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].valeur").value(15))
                .andExpect(jsonPath("$[0].categorieCode").doesNotExist())
                .andExpect(jsonPath("$[0].structureId").doesNotExist());

        // Second recalcul : upsert, pas de doublon (même nombre de lignes).
        long avant = indicateurs.count();
        mockMvc.perform(post("/internal/audit/indicateurs/recalculer"))
                .andExpect(status().isOk());
        assertThat(indicateurs.count()).isEqualTo(avant);
    }
}
