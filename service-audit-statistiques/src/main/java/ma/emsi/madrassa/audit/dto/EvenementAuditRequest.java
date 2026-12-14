package ma.emsi.madrassa.audit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * Contrat d'ingestion des événements d'audit (tous services → Audit,
 * guide global §9). L'id vient de l'émetteur et sert d'idempotence.
 */
public record EvenementAuditRequest(
        @NotNull UUID id,
        @NotBlank @Size(max = 60) String sourceService,
        UUID acteurId,
        @NotBlank @Size(max = 80) String action,
        @NotBlank @Size(max = 60) String cibleType,
        @NotBlank @Size(max = 100) String cibleId,
        @Size(max = 10000) String details,
        Instant horodatage) {}
