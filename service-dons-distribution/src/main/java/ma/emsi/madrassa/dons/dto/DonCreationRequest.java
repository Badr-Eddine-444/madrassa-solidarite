package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Proposition de don (RM-03) : un seul donateur, une catégorie, cible facultative. */
public record DonCreationRequest(
        @NotBlank String categorieCode,
        @NotNull @Positive Integer quantiteProposee,
        @NotBlank @Size(max = 30) String unite,
        UUID besoinCibleId,
        @Size(max = 500) String etatDescriptif) {}
