package ma.emsi.madrassa.dons.client;

import java.util.UUID;
import ma.emsi.madrassa.dons.exception.RegleMetierException;
import ma.emsi.madrassa.dons.exception.ServiceIndisponibleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

/**
 * Client interne vers service-utilisateurs-structures (Badr) :
 * {@code GET /internal/structures/{id}} (RM-01). Une structure introuvable
 * ou non validée donne {@link RegleMetierException} ; un service
 * injoignable donne 503 — jamais accepté silencieusement.
 */
@Component
public class StructuresClient {

    private final RestClient restClient;

    public StructuresClient(
            @Value("${app.structures.base-url:http://localhost:8081}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
    }

    public StructureInterne getStructure(UUID structureId) {
        try {
            return restClient
                    .get()
                    .uri("/internal/structures/{id}", structureId)
                    .retrieve()
                    .body(StructureInterne.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new RegleMetierException(
                    "Structure inexistante : " + structureId + " (RM-01)");
        } catch (ResourceAccessException e) {
            throw new ServiceIndisponibleException(
                    "service-utilisateurs-structures indisponible : validation RM-01 impossible");
        }
    }

    /** RM-01 : exige une structure existante et validée par Badr. */
    public void exigerStructureValidee(UUID structureId) {
        StructureInterne structure = getStructure(structureId);
        if (structure == null || !structure.validee()) {
            throw new RegleMetierException(
                    "Structure non validée : " + structureId + " (RM-01)");
        }
    }
}
