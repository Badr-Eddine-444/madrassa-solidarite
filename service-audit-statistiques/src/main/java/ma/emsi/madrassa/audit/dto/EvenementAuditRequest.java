package ma.emsi.madrassa.audit.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Contrat d'ingestion des événements d'audit (tous services → Audit).
 *
 * <p>Compatible avec le payload réel des émetteurs 8081/8082 de Badr
 * ({@code AuditEventRequest} : {@code serviceSource, acteurId, action,
 * entiteType, entiteId, details, horodatage}, sans {@code id}) et avec
 * l'ancien payload de l'émetteur dons (id d'idempotence fourni,
 * {@code cibleType}/{@code cibleId}). L'id est optionnel : absent → généré
 * côté serveur (le flux Badr n'en fournit pas) ; présent → honoré pour
 * l'idempotence quand l'émetteur le fournit.
 */
public record EvenementAuditRequest(
        UUID id,
        @JsonProperty("sourceService") @JsonAlias("serviceSource")
                @NotBlank @Size(max = 60) String sourceService,
        UUID acteurId,
        @JsonAlias("action") @NotBlank @Size(max = 80) String action,
        @JsonProperty("cibleType") @JsonAlias("entiteType")
                @NotBlank @Size(max = 60) String cibleType,
        @JsonProperty("cibleId") @JsonAlias("entiteId")
                @NotBlank @Size(max = 100) String cibleId,
        @Size(max = 10000) String details,
        Instant horodatage) {

    /** Id effectif : celui de l'émetteur s'il est fourni, sinon généré. */
    public UUID idEffectif() {
        return id != null ? id : UUID.randomUUID();
    }
}
