package ma.emsi.madrassa.audit.dto;

import java.time.Instant;
import java.util.UUID;
import ma.emsi.madrassa.audit.entity.EvenementAudit;

public record EvenementAuditResponse(
        UUID id,
        String sourceService,
        UUID acteurId,
        String action,
        String cibleType,
        String cibleId,
        String details,
        Instant horodatage) {

    public static EvenementAuditResponse of(EvenementAudit e) {
        return new EvenementAuditResponse(
                e.getId(),
                e.getSourceService(),
                e.getActeurId(),
                e.getAction(),
                e.getCibleType(),
                e.getCibleId(),
                e.getDetails(),
                e.getHorodatage());
    }
}
