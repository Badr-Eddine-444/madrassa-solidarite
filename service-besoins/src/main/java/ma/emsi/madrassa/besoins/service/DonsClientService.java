package ma.emsi.madrassa.besoins.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DonsClientService {

    private static final Logger log = LoggerFactory.getLogger(DonsClientService.class);
    private static final ParameterizedTypeReference<Map<String, Integer>> MAP_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient donsRestClient;

    public DonsClientService(@Qualifier("donsRestClient") RestClient donsRestClient) {
        this.donsRestClient = donsRestClient;
    }

    public Map<UUID, Integer> getCouvertures(Collection<UUID> besoinIds) {
        Map<UUID, Integer> result = new HashMap<>();
        if (besoinIds == null || besoinIds.isEmpty()) {
            return result;
        }
        besoinIds.forEach(id -> result.put(id, 0));

        String joinedIds = besoinIds.stream()
                .map(UUID::toString)
                .collect(Collectors.joining(","));

        try {
            Map<String, Integer> raw = donsRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/couvertures")
                            .queryParam("besoinIds", joinedIds)
                            .build())
                    .retrieve()
                    .body(MAP_TYPE);

            if (raw != null) {
                raw.forEach((key, value) -> {
                    try {
                        UUID id = UUID.fromString(key);
                        if (result.containsKey(id) && value != null) {
                            result.put(id, Math.max(0, value));
                        }
                    } catch (IllegalArgumentException ignored) {
                        log.debug("Clé besoinId invalide ignorée dans la réponse couvertures");
                    }
                });
            }
        } catch (Exception ex) {
            log.warn("Service dons indisponible pour le calcul des couvertures, fallback à 0 : {}", ex.getMessage());
        }

        return result;
    }
}
