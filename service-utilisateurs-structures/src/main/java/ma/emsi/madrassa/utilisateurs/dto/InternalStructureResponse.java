package ma.emsi.madrassa.utilisateurs.dto;

import ma.emsi.madrassa.utilisateurs.entity.StatutStructure;
import ma.emsi.madrassa.utilisateurs.entity.TypeStructure;

import java.util.UUID;

public record InternalStructureResponse(
        UUID id,
        String nom,
        TypeStructure type,
        StatutStructure statut,
        boolean validee
) {
}
