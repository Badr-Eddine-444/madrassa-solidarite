package ma.emsi.madrassa.utilisateurs.dto;

import jakarta.validation.constraints.NotBlank;

public record MotifRequest(
        @NotBlank(message = "Le motif est obligatoire")
        String motif
) {
}
