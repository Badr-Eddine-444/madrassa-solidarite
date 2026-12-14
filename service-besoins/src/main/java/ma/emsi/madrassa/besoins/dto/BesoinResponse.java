package ma.emsi.madrassa.besoins.dto;

import ma.emsi.madrassa.besoins.entity.EtatCouverture;
import ma.emsi.madrassa.besoins.entity.PrioriteBesoin;
import ma.emsi.madrassa.besoins.entity.StatutBesoin;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record BesoinResponse(
        UUID id,
        UUID structureId,
        Integer categorieId,
        String categorieLibelle,
        String titre,
        String description,
        Integer quantiteDemandee,
        String unite,
        PrioriteBesoin priorite,
        String region,
        String ville,
        LocalDate echeance,
        StatutBesoin statut,
        Long version,
        LocalDateTime dateCreation,
        int quantiteCouverte,
        EtatCouverture etatCouverture
) {
}
