package ma.emsi.madrassa.dons.config;

import java.util.Set;
import java.util.UUID;

/**
 * Identité de l'appelant.
 *
 * <p>TRANSITOIRE (Sprint 1) : lue depuis les en-têtes {@code X-Utilisateur-Id}
 * et {@code X-Utilisateur-Roles} posés par la Gateway. À remplacer par la
 * validation du JWT émis par service-utilisateurs-structures dès que le
 * contrat JWT de Badr est figé (semaines 5–7 du guide personnel). L'identité
 * ne viendra jamais du corps de la requête (§9 du guide de Yassir).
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
