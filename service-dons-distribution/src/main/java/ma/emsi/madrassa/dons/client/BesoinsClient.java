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
 * Client interne vers service-besoins (Badr) : vérifie l'existence du besoin
 * ciblé via {@code GET /internal/v1/besoins/{id}} (guide global §9). Tant que
 * ce service n'expose pas encore cet endpoint, un don ciblé est refusé en 503 —
 * jamais accepté silencieusement.
 */
@Component
public class BesoinsClient {

    private final RestClient restClient;

    public BesoinsClient(@Value("${app.besoins.base-url:http://localhost:8082}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
    }

    public void verifierBesoinExistant(UUID besoinId) {
        try {
            restClient.get().uri("/internal/v1/besoins/{id}", besoinId).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.NotFound e) {
            throw new RessourceIntrouvableException("Besoin ciblé introuvable : " + besoinId);
        } catch (ResourceAccessException e) {
            throw new ServiceIndisponibleException(
                    "service-besoins indisponible : vérification du besoin ciblé impossible");
        }
    }
}
