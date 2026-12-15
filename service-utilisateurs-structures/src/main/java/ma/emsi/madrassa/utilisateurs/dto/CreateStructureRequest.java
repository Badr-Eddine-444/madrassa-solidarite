package ma.emsi.madrassa.utilisateurs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.emsi.madrassa.utilisateurs.entity.TypeStructure;

public record CreateStructureRequest(
        @NotBlank(message = "Le nom de la structure est obligatoire")
        @Size(max = 150, message = "Le nom ne doit pas dépasser 150 caractères")
        String nom,

        @NotNull(message = "Le type de structure est obligatoire")
        TypeStructure type,

        @NotBlank(message = "La région est obligatoire")
        @Size(max = 100, message = "La région ne doit pas dépasser 100 caractères")
        String region,

        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 100, message = "La ville ne doit pas dépasser 100 caractères")
        String ville,

        @NotBlank(message = "Le contact est obligatoire")
        @Size(max = 150, message = "Le contact ne doit pas dépasser 150 caractères")
        String contact
) {
}
