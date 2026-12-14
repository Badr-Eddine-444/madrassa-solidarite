package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Annulation d'un don : motif obligatoire, historisé (§7.2). */
public record AnnulationRequest(@NotBlank @Size(max = 500) String motif) {}
