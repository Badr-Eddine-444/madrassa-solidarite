package ma.emsi.madrassa.besoins.dto;

import ma.emsi.madrassa.besoins.entity.StatutBesoin;

import java.util.UUID;

public record InternalBesoinResponse(
        UUID id,
        UUID structureId,
        Integer categorieId,
        String categorieLibelle,
        String titre,
        Integer quantiteDemandee,
        String unite,
        StatutBesoin statut
) {
}
