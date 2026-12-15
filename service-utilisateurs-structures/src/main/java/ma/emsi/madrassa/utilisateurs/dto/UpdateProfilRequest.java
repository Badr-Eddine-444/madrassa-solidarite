package ma.emsi.madrassa.utilisateurs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfilRequest(
        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
        String nom,

        @Size(max = 100, message = "Le mot de passe ne doit pas dépasser 100 caractères")
        String nouveauMotDePasse
) {
}
