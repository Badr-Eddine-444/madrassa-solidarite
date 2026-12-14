package ma.emsi.madrassa.dons.entity;

/**
 * Statut global du Don (cahier des charges v1.3, §10.2) : agrégé depuis les
 * Affectations (Sprints suivants). La décision d'acceptation/refus est portée
 * par l'Affectation, pas par le Don (RM-04).
 */
public enum StatutDon {
    PROPOSE,
    PARTIELLEMENT_AFFECTE,
    AFFECTE,
    PARTIELLEMENT_DISTRIBUE,
    DISTRIBUE,
    ANNULE
}
