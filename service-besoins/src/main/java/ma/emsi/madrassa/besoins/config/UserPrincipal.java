package ma.emsi.madrassa.besoins.config;

import java.util.List;
import java.util.UUID;

public record UserPrincipal(
        UUID id,
        String email,
        List<String> roles,
        UUID structureId
) {
}
