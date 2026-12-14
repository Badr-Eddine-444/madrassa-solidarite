package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

/** Création d'une affectation par le coordinateur (RM-05). */
public record AffectationCreationRequest(
        @NotNull UUID donId,
        @NotNull UUID besoinId,
        @NotNull @Positive Integer quantite) {}
