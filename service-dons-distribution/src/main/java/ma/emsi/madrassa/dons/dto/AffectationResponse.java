package ma.emsi.madrassa.dons.dto;

import java.time.Instant;
import java.util.UUID;
import ma.emsi.madrassa.dons.entity.Affectation;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;
import ma.emsi.madrassa.dons.entity.StatutAffectation;

public record AffectationResponse(
        UUID id,
        UUID donId,
        UUID besoinId,
        UUID structureId,
        UUID operationId,
        int quantiteAffectee,
        Integer quantiteAcceptee,
        DecisionAffectation decision,
        String motifDecision,
        Instant dateDecision,
        UUID decidePar,
        StatutAffectation statut,
        Instant dateCreation,
        Instant dateModification) {

    public static AffectationResponse of(Affectation a) {
        return new AffectationResponse(
                a.getId(),
                a.getDonId(),
                a.getBesoinId(),
                a.getStructureId(),
                a.getOperationId(),
                a.getQuantiteAffectee(),
                a.getQuantiteAcceptee(),
                a.getDecision(),
                a.getMotifDecision(),
                a.getDateDecision(),
                a.getDecidePar(),
                a.getStatut(),
                a.getDateCreation(),
                a.getDateModification());
    }
}
