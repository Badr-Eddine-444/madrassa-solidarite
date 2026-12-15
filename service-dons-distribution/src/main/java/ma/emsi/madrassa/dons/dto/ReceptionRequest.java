package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

/**
 * Confirmation de réception (RM-08) : quantité > 0 + date obligatoires ;
 * commentaire obligatoire si le matériel est signalé non conforme.
 * L'auteur est lu depuis l'identité, jamais depuis le corps.
 */
public record ReceptionRequest(
        @NotNull @Positive Integer quantiteRecue,
        @NotNull LocalDate dateReception,
        Boolean conforme,
        String commentaireEcart) {}
