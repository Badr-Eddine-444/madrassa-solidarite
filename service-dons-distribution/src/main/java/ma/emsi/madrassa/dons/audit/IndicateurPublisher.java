package ma.emsi.madrassa.dons.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.client.RestClient;

/**
 * Déclenchement du recalcul des indicateurs publics (F9) côté
 * service-audit-statistiques, après commit de la transaction métier.
 *
 * <p>Non bloquant (même pattern que {@link AuditEvenementPublisher}) : un échec
 * est journalisé en WARN et ne fait pas échouer l'action métier ; le recalcul
 * est idempotent (reconstruction complète depuis le journal d'audit), un
 * échec ponctuel se corrige au prochain déclenchement.
 */
@Component
public class IndicateurPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(IndicateurPublisher.class);

    private final RestClient restClient;

    public IndicateurPublisher(
            @Value("${app.audit.base-url:http://localhost:8084}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
    }

    /** À appeler dans la transaction métier : envoi différé après commit. */
    public void demanderRecalculApresCommit(String actionDeclenchante) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            envoyer(actionDeclenchante);
                        }
                    });
        } else {
            envoyer(actionDeclenchante);
        }
    }

    /** Déclenchement direct (synchrone, pour les tests) : même appel HTTP. */
    public void envoyer(String actionDeclenchante) {
        try {
            restClient
                    .post()
                    .uri("/internal/audit/indicateurs/recalculer")
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            LOG.warn(
                    "Recalcul des indicateurs non transmis (declencheur={}) : {}",
                    actionDeclenchante,
                    e.toString());
        }
    }

}
