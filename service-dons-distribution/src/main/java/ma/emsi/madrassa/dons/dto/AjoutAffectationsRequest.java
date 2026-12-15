package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.UUID;

/** Ajout d'affectations acceptées à une opération (RM-07). */
public record AjoutAffectationsRequest(@NotEmpty List<UUID> affectationIds) {}
