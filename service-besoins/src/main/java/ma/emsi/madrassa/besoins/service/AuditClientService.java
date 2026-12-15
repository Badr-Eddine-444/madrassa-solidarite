package ma.emsi.madrassa.besoins.service;

import ma.emsi.madrassa.besoins.dto.AuditEventRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditClientService {

    private static final Logger log = LoggerFactory.getLogger(AuditClientService.class);
    private static final String SERVICE_SOURCE = "service-besoins";

    private final RestClient auditRestClient;

    public AuditClientService(@Qualifier("auditRestClient") RestClient auditRestClient) {
        this.auditRestClient = auditRestClient;
    }

    public void envoyerEvenement(UUID acteurId, String action, UUID besoinId, String details) {
        AuditEventRequest event = new AuditEventRequest(
                SERVICE_SOURCE,
                acteurId,
                action,
                "BESOIN",
                besoinId,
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
            log.warn("Impossible d'envoyer l'événement d'audit {} (BESOIN:{}) : {}",
                    action, besoinId, ex.getMessage());
        }
    }
}
