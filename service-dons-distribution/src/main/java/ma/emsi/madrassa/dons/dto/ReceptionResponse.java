package ma.emsi.madrassa.dons.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.ConfirmationReception;

/** Ligne de réception avec le cumul et le solde restant recalculés côté serveur. */
public record ReceptionResponse(
        UUID id,
        UUID affectationId,
        int quantiteRecue,
        LocalDate dateReception,
        boolean conforme,
        String commentaireEcart,
        UUID confirmePar,
        Instant dateCreation,
        long cumulRecu,
        long soldeRestant) {

    public static ReceptionResponse of(ConfirmationReception c, long cumulRecu, long soldeRestant) {
        return new ReceptionResponse(
                c.getId(),
                c.getAffectationId(),
                c.getQuantiteRecue(),
                c.getDateReception(),
                c.isConforme(),
                c.getCommentaireEcart(),
                c.getConfirmePar(),
                c.getDateCreation(),
                cumulRecu,
                soldeRestant);
    }
}
