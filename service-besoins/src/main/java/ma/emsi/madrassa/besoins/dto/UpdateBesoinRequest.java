package ma.emsi.madrassa.besoins.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ma.emsi.madrassa.besoins.entity.PrioriteBesoin;

import java.time.LocalDate;

public record UpdateBesoinRequest(
        @NotNull(message = "La catégorie est obligatoire")
        Integer categorieId,

        @NotBlank(message = "Le titre est obligatoire")
        @Size(max = 150, message = "Le titre ne doit pas dépasser 150 caractères")
        String titre,

        String description,

        @NotNull(message = "La quantité demandée est obligatoire")
        @Min(value = 1, message = "La quantité demandée doit être strictement positive")
        Integer quantiteDemandee,

        @Size(max = 50, message = "L'unité ne doit pas dépasser 50 caractères")
        String unite,

        @NotNull(message = "La priorité est obligatoire")
        PrioriteBesoin priorite,

        @NotBlank(message = "La région est obligatoire")
        @Size(max = 100, message = "La région ne doit pas dépasser 100 caractères")
        String region,

        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 100, message = "La ville ne doit pas dépasser 100 caractères")
        String ville,

        LocalDate echeance
) {
}
