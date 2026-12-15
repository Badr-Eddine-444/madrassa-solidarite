package ma.emsi.madrassa.besoins.dto;

import java.time.Instant;
import java.util.UUID;

public record AuditEventRequest(
        String serviceSource,
        UUID acteurId,
        String action,
        String entiteType,
        UUID entiteId,
        String details,
        Instant horodatage
) {
}
