package ma.emsi.madrassa.dons.client;

import java.util.UUID;

/**
 * Vue du besoin exposée par service-besoins via
 * {@code GET /internal/besoins/{id}} — contrat réel vérifié dans
 * {@code service-besoins/.../dto/InternalBesoinResponse.java} :
 * quantité demandée, unité, catégorie (id + libellé), titre, statut,
 * structureId.
 */
public record BesoinInterne(
        UUID id,
        UUID structureId,
        Integer categorieId,
        String categorieLibelle,
        String titre,
        Integer quantiteDemandee,
        String unite,
        String statut) {}
