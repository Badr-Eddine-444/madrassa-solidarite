package ma.emsi.madrassa.dons.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.OperationDistribution;
import ma.emsi.madrassa.dons.entity.StatutOperation;

public record OperationResponse(
        UUID id,
        String reference,
        UUID coordinateurId,
        StatutOperation statut,
        LocalDate datePrevue,
        Instant dateCloture,
        String notes,
        Instant dateCreation,
        Instant dateModification,
        List<AffectationResponse> affectations) {

    public static OperationResponse of(OperationDistribution op, List<AffectationResponse> affectations) {
        return new OperationResponse(
                op.getId(),
                op.getReference(),
                op.getCoordinateurId(),
                op.getStatut(),
                op.getDatePrevue(),
                op.getDateCloture(),
                op.getNotes(),
                op.getDateCreation(),
                op.getDateModification(),
                affectations);
    }
}
