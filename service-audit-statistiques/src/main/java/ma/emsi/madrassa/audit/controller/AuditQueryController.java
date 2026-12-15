package ma.emsi.madrassa.audit.controller;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import ma.emsi.madrassa.audit.dto.EvenementAuditResponse;
import ma.emsi.madrassa.audit.dto.PageResponse;
import ma.emsi.madrassa.audit.service.AuditService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consultation du journal d'audit, réservée à l'ADMIN (RM-12, moindre
 * privilège). TRANSITOIRE : le rôle est lu depuis l'en-tête posé par la
 * Gateway, en attendant la validation JWT (contrat de Badr à figer).
 */
@RestController
@RequestMapping("/api/v1/evenements")
public class AuditQueryController {

    private final AuditService auditService;

    public AuditQueryController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    public PageResponse<EvenementAuditResponse> consulter(
            @RequestHeader(value = "X-Utilisateur-Roles", required = false) String roles,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String cibleType,
            @RequestParam(required = false) String cibleId,
            @RequestParam(required = false) UUID acteurId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    Instant debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    Instant fin,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int taille) {
        if (!aRoleAdmin(roles)) {
            throw new AccesRefuseAuditException("Lecture du journal d'audit réservée à l'ADMIN");
        }
        return auditService.consulter(action, cibleType, cibleId, acteurId, debut, fin, page, taille);
    }

    /**
     * ADMIN doit être un rôle exact (token séparé par virgule), pas une
     * sous-chaîne : « NOTADMIN » ou « ADMINISTRATEUR » ne suffisent pas
     * (revue sécurité Sprint 6, moindre privilège).
     */
    static boolean aRoleAdmin(String rolesHeader) {
        if (rolesHeader == null) {
            return false;
        }
        return Arrays.stream(rolesHeader.split(","))
                .map(String::trim)
                .anyMatch("ADMIN"::equalsIgnoreCase);
    }

    public static class AccesRefuseAuditException extends RuntimeException {
        public AccesRefuseAuditException(String message) {
            super(message);
        }
    }
}
