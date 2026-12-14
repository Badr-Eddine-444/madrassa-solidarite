package ma.emsi.madrassa.dons.audit;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement d'audit émis vers service-audit-statistiques (RM-12).
 * L'id est généré ici et sert de clé d'idempotence côté audit : un ré-envoi
 * du même événement n'est jamais enregistré deux fois.
 */
public record EvenementAuditCommand(
        UUID id,
        UUID acteurId,
        String action,
        String cibleType,
        String cibleId,
        String details,
        Instant horodatage) {}
