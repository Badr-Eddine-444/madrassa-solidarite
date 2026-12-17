package ma.emsi.madrassa.audit.controller;

import jakarta.validation.Valid;
import java.net.URI;
import ma.emsi.madrassa.audit.dto.EvenementAuditRequest;
import ma.emsi.madrassa.audit.dto.EvenementAuditResponse;
import ma.emsi.madrassa.audit.service.AuditService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint interne d'ingestion des événements d'audit.
 * {@code POST /internal/audit/evenements} = chemin réel des émetteurs
 * 8081/8082 de Badr ; {@code POST /internal/v1/evenements} conservé pour
 * mon publisher historique et ses tests. Non exposé par la Gateway
 * (le filtre Gateway rejette /internal/**) : seuls les services l'appellent.
 */
@RestController
public class EvenementAuditController {

    private final AuditService auditService;

    public EvenementAuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @PostMapping({"/internal/audit/evenements", "/internal/v1/evenements"})
    public ResponseEntity<EvenementAuditResponse> ingerer(
            @Valid @RequestBody EvenementAuditRequest request) {
        EvenementAuditResponse evenement = auditService.ingerer(request);
        return ResponseEntity.created(URI.create("/internal/audit/evenements/" + evenement.id()))
                .body(evenement);
    }
}
