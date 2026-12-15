package ma.emsi.madrassa.utilisateurs.dto;

import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.entity.TypeStructure;

import java.time.LocalDateTime;
import java.util.UUID;

public record StructureResponse(
        UUID id,
        String nom,
        TypeStructure type,
        String region,
        String ville,
        String contact,
        StatutStructure statut,
        String motif,
        LocalDateTime dateValidation
) {
}
