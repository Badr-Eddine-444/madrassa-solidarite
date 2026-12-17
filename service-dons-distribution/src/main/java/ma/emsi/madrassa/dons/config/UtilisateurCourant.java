package ma.emsi.madrassa.dons.config;

import java.util.Set;
import java.util.UUID;

/**
 * Identité de l'appelant.
 *
 * <p>Identité transmise par la Gateway (JwtGatewayFilter de Badr) via les
 * en-têtes {@code X-User-Id}, {@code X-User-Roles} et {@code X-Structure-Id}
 * (anciennement {@code X-Utilisateur-Id} / {@code X-Utilisateur-Roles} aux
 * Sprints 1-5, acceptés en repli). L'identité ne viendra jamais du corps de
 * la requête. Rôles réels de l'équipe : DONATEUR, REPRESENTANT,
 * COORDINATEUR, ADMIN.
 */
public record UtilisateurCourant(UUID id, Set<String> roles, UUID structureId) {

    /** Sprint 1 : compatibilité (structureId inconnu, ex. simple donateur). */
    public UtilisateurCourant(UUID id, Set<String> roles) {
        this(id, roles, null);
    }

    public boolean aRole(String role) {
        return roles != null && roles.contains(role);
    }
}
