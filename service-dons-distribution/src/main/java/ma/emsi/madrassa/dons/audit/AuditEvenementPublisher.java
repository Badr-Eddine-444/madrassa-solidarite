package ma.emsi.madrassa.dons.audit;

import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;

/**
 * Publication des événements d'audit vers le contrat réel des émetteurs
 * 8081/8082 de Badr : {@code POST /internal/audit/evenements} du
 * service-audit-statistiques. {@code POST /internal/v1/evenements} est
 * conservé pour les émetteurs historiques (Sprints 1-5).
 *
 * <p>Envoi après commit de la transaction métier, non bloquant : un échec
 * d'audit est journalisé en WARN et ne fait pas échouer l'action métier
 * (Sprint 1 ; un journal tampon type outbox est une évolution ultérieure à
 * arbitrer avec Badr, §4.3 du guide de Yassir). L'id d'événement assure
 * l'idempotence côté réception (l'émetteur Badr n'en fournit pas : id
 * généré côté serveur).
 */
@Component
public class AuditEvenementPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(AuditEvenementPublisher.class);

    static final String SOURCE_SERVICE = "service-dons-distribution";

    private final RestClient restClient;

    public AuditEvenementPublisher(
            @Value("${app.audit.base-url:http://localhost:8084}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
    }

    /** À appeler dans la transaction métier : envoi différé après commit. */
    public void publierApresCommit(EvenementAuditCommand commande) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            envoyer(commande);
                        }
                    });
        } else {
            envoyer(commande);
        }
    }

    public void publier(UUID acteurId, String action, String cibleType, String cibleId, String details) {
        publierApresCommit(
                new EvenementAuditCommand(
                        UUID.randomUUID(), acteurId, action, cibleType, cibleId, details, Instant.now()));
    }

    void envoyer(EvenementAuditCommand commande) {
        try {
            restClient
                    .post()
                    .uri("/internal/audit/evenements")
                    .body(new EvenementAuditRequest(
                            commande.id(),
                            SOURCE_SERVICE,
                            commande.acteurId(),
                            commande.action(),
                            commande.cibleType(),
                            commande.cibleId(),
                            commande.details(),
                            commande.horodatage()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            LOG.warn(
                    "Audit non transmis (action={}, cible={}/{}): {}",
                    commande.action(),
                    commande.cibleType(),
                    commande.cibleId(),
                    e.toString());
        }
    }

    record EvenementAuditRequest(
            UUID id,
            String sourceService,
            UUID acteurId,
            String action,
            String cibleType,
            String cibleId,
            String details,
            Instant horodatage) {}
}
