package ma.emsi.madrassa.dons.entity;

/**
 * Statut d'exécution de l'affectation (référentiel §3, STATUT_AFFECTATION).
 * Sprint 2 : PROPOSEE / ACCEPTEE / PARTIELLEMENT_ACCEPTEE / REFUSEE / ANNULEE.
 * EN_COLLECTE, PARTIELLEMENT_RECUE, RECUE, CONTESTEE arrivent avec les
 * opérations et réceptions (Sprint 3).
 */
public enum StatutAffectation {
    PROPOSEE,
    ACCEPTEE,
    PARTIELLEMENT_ACCEPTEE,
    REFUSEE,
    EN_COLLECTE,
    PARTIELLEMENT_RECUE,
    RECUE,
    CONTESTEE,
    ANNULEE
}
