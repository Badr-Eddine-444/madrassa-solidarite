package ma.emsi.madrassa.audit.controller;

import jakarta.validation.Valid;
import java.net.URI;
import ma.emsi.madrassa.audit.dto.EvenementAuditRequest;
import ma.emsi.madrassa.audit.dto.EvenementAuditResponse;
import ma.emsi.madrassa.audit.service.AuditService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint interne d'ingestion des événements d'audit (guide global §9).
 * Non exposé par la Gateway : seuls les services l'appellent.
 */
@RestController
@RequestMapping("/internal/v1/evenements")
public class EvenementAuditController {

    private final AuditService auditService;

    public EvenementAuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @PostMapping
    public ResponseEntity<EvenementAuditResponse> ingerer(
            @Valid @RequestBody EvenementAuditRequest request) {
        EvenementAuditResponse evenement = auditService.ingerer(request);
        return ResponseEntity.created(URI.create("/internal/v1/evenements/" + evenement.id()))
                .body(evenement);
    }
}
