package ma.emsi.madrassa.utilisateurs.service;

import ma.emsi.madrassa.utilisateurs.dto.AuditEventRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditClientService {

    private static final Logger log = LoggerFactory.getLogger(AuditClientService.class);
    private static final String SERVICE_SOURCE = "service-utilisateurs-structures";

    private final RestClient auditRestClient;

    public AuditClientService(RestClient auditRestClient) {
        this.auditRestClient = auditRestClient;
    }

    public void envoyerEvenement(UUID acteurId, String action, String entiteType, UUID entiteId, String details) {
        AuditEventRequest event = new AuditEventRequest(
                SERVICE_SOURCE,
                acteurId,
                action,
                entiteType,
                entiteId,
                details,
                Instant.now()
        );
        try {
            auditRestClient.post()
                    .uri("/internal/audit/evenements")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(event)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Impossible d'envoyer l'événement d'audit {} ({}:{}) : {}",
                    action, entiteType, entiteId, ex.getMessage());
        }
    }
}
