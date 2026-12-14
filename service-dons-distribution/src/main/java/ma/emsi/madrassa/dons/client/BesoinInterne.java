package ma.emsi.madrassa.dons.client;

import java.util.UUID;

/**
 * Vue du besoin exposée par service-besoins via
 * {@code GET /internal/v1/besoins/{id}} (guide global §9) :
 * quantité demandée, unité, catégorie, statut, structureId.
 */
public record BesoinInterne(
        UUID id,
        UUID structureId,
        String categorieCode,
        String unite,
        int quantiteDemandee,
        String statut) {}
