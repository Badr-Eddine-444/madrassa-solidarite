package ma.emsi.madrassa.dons.client;

import java.util.UUID;

/**
 * Vue de la structure exposée par service-utilisateurs-structures via
 * {@code GET /internal/structures/{id}} — contrat réel vérifié dans
 * {@code InternalStructureResponse} (8081) : {id, nom, type, statut, validee}.
 */
public record StructureInterne(
        UUID id,
        String nom,
        String type,
        String statut,
        boolean validee) {}
