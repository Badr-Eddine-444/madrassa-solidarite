package ma.emsi.madrassa.utilisateurs.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.Set;

public record UpdateRolesRequest(
        @NotEmpty(message = "La liste des rôles ne peut pas être vide")
        Set<@NotBlank(message = "Le code de rôle ne peut pas être vide") String> roles
) {
}
