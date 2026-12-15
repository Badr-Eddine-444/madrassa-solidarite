package ma.emsi.madrassa.dons.dto;

import java.time.LocalDate;

/** Création d'une opération de distribution (RM-07). Rôle : COORDINATEUR. */
public record OperationCreationRequest(LocalDate datePrevue, String notes) {}
