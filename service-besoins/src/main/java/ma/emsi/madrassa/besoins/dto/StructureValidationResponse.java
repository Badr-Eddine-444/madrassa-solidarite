package ma.emsi.madrassa.besoins.dto;

import java.util.UUID;

public record StructureValidationResponse(
        UUID id,
        String nom,
        String type,
        String statut,
        boolean validee
) {
}
