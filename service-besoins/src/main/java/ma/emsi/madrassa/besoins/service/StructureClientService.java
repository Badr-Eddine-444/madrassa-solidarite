package ma.emsi.madrassa.besoins.service;

import ma.emsi.madrassa.besoins.dto.StructureValidationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.UUID;

@Service
public class StructureClientService {

    private static final Logger log = LoggerFactory.getLogger(StructureClientService.class);

    private final RestClient utilisateursRestClient;

    public StructureClientService(@Qualifier("utilisateursRestClient") RestClient utilisateursRestClient) {
        this.utilisateursRestClient = utilisateursRestClient;
    }

    public boolean estStructureValidee(UUID structureId) {
        try {
            StructureValidationResponse response = utilisateursRestClient.get()
                    .uri("/internal/structures/{id}", structureId)
                    .retrieve()
                    .body(StructureValidationResponse.class);
            return response != null && response.validee();
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("Structure {} introuvable lors de la vérification RM-01", structureId);
            return false;
        } catch (Exception ex) {
            log.warn("Impossible de vérifier la structure {} auprès de service-utilisateurs-structures : {}",
                    structureId, ex.getMessage());
            return false;
        }
    }
}
