package ma.emsi.madrassa.dons.dto;

import jakarta.validation.constraints.NotNull;
import ma.emsi.madrassa.dons.entity.StatutOperation;

/** Avancement du statut d'une opération (RM-07, RM-09). */
public record OperationStatutRequest(@NotNull StatutOperation statut) {}
