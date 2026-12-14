package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.emsi.madrassa.dons.entity.DecisionAffectation;

/**
 * Décision du représentant destinataire (RM-04) : acceptation totale
 * (quantiteAcceptee absente = quantité affectée), partielle, ou refus
 * (motif obligatoire — contrôlé dans le service : 422).
 */
public record DecisionRequest(
        @NotNull DecisionAffectation decision,
        Integer quantiteAcceptee,
        @Size(max = 500) String motif) {}
