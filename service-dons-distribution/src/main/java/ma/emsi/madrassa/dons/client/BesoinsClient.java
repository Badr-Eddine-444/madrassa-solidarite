package ma.emsi.madrassa.dons.client;

import java.util.UUID;
import ma.emsi.madrassa.dons.exception.RessourceIntrouvableException;
import ma.emsi.madrassa.dons.exception.ServiceIndisponibleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Client interne vers service-besoins (Badr) : {@code GET /internal/besoins/{id}}
 * (contrat réel vérifié dans InternalBesoinController). Un besoin introuvable
 * donne 404, un service injoignable donne 503 — jamais de réponse inventée
 * localement.
 */
@Component
public class BesoinsClient {

    private final RestClient restClient;

    public BesoinsClient(@Value("${app.besoins.base-url:http://localhost:8082}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
    }

    public BesoinInterne getBesoin(UUID besoinId) {
        try {
            return restClient
                    .get()
                    .uri("/internal/besoins/{id}", besoinId)
                    .retrieve()
                    .body(BesoinInterne.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new RessourceIntrouvableException("Besoin introuvable : " + besoinId);
        } catch (ResourceAccessException e) {
            throw new ServiceIndisponibleException(
                    "service-besoins indisponible : lecture du besoin impossible");
        }
    }

    /** Vérification d'existence (création de don ciblé, Sprint 1). */
    public void verifierBesoinExistant(UUID besoinId) {
        getBesoin(besoinId);
    }
}
