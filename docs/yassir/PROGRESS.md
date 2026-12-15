# Suivi Yassir — MadrassaSolidarité

- **Sprint courant** : Sprint 6 (Charge + concurrence, exceptions complètes, revue sécurité, documentation finale) — implémenté et testé, en attente de validation avant commit. **Correctif post-Sprint 6 (accessibilité UI)** : les 6 écrans du périmètre sont désormais routés et navigables dans le navigateur (routes dans `app.routes.ts` vide→complété, `provideHttpClient()` sans intercepteur, bandeau de navigation `features/navigation/`, placeholder généré retiré de `app.html`) ; APIs via la Gateway (8080, routes à déclarer par Badr). `ng build` OK, Angular 33/33 verts, aucun fichier de Badr/collectif modifié (voir `sprints/accessibilite-ui.md`).
- **Branche courante** : `feature/sprint6-yassir` depuis `feature/sprint5-yassir` (Sprint 5 commité par Yassir). Sprint 6 + correctif accessibilité UI non commités (à valider).
- **Phase courante** : Sprint 6 terminé (Dons 63 + Audit 8 + Angular 31 verts). **Planning Yassir (Sprints 0–6) terminé** ; prochain : validation Yassir → commit → démo finale.

## Tâches terminées
- [x] Sprint 0 : audit + validation socle (`sprints/sprint0-report.md`)
- [x] Sprint 1 : Dons + Audit minimal idempotent — commité/poussé par Yassir (7805f56) (`sprints/sprint1-report.md`)
- [x] Sprint 2 : Affectations (création, décision RM-04, RM-06, RM-11, couvertures acceptées) — commité par Yassir (8614e39) (`sprints/sprint2-report.md`)
- [x] Sprint 3 : Opérations de distribution (RM-07, transitions RM-09, clôture conditionnée) + réceptions partielles/écarts (RM-08, append-only) + quantité reçue dans les couvertures + compteurs du don unifiés dans `ReceptionService.recalculerDon` (`sprints/sprint3-report.md`)
- [x] Sprint 4 : sérialisation par besoin (`verrou_besoin` V7, insertion atomique + verrou pessimiste, ordre don → besoin) + test PostgreSQL réel de double affectation simultanée (15 vs 16 sur besoin de 30 → 1×201, 1×409) ; écrans Angular dons (proposer/mes dons/annulation) et décisions (à-decider, accepter/partiel/refuser) (`sprints/sprint4-report.md`)
- [x] Sprint 5 : indicateurs publics F9 (`indicateur_agregat` V3 conforme référentiel §7.3, recalcul idempotent depuis le journal, clés `QUANTITES_RECUES`/`DONS_DISTRIBUES`, lecture publique `GET /api/v1/indicateurs`, recalcul interne) ; endpoints coordinateur/réceptions `disponibles`/`mes-affectations` ; écrans Angular coordinateur (non-ciblés, création d'affectation, regroupement, opérations), réceptions représentant (RM-08 + historique append-only), journal d'audit admin (RM-12) et vue publique indicateurs (`sprints/sprint5-report.md`)
- [x] Sprint 6 : charge/concurrence (~1000 dons semés en JDBC batch ; course 16 threads × 40 sur besoin de 500 → 12×201/4×409, somme réservée = 480 ≤ 500 ; réceptions concurrentes 20+10+5 sur plafond 30 → 2 créées/1×409) ; revue sécurité par lecture de code (historique des réceptions restreint coordinateur/représentant destinataire/donateur propriétaire — fermeture IDOR ; lectures d'opérations réservées COORDINATEUR/REPRESENTANT — 403 donateur ; rôle ADMIN exact par token, plus de sous-chaîne) ; chemins d'exception couverts (401/403/404/409/422/400 déjà prouvés par les suites, + nouveaux tests) ; documentation finale (`sprints/sprint6-report.md`)
- [x] Tests Sprint 6 : Dons 63 + Audit 8 + Angular 31 = **102/102 verts**

## Tâches restantes
- [ ] Validation Yassir du Sprint 6 → commit (à autoriser) → démonstration finale
- [ ] Hors planning Yassir : branchement frontend collectif (routes + intercepteur JWT), JWT de Badr, arbitrage divergences référentiel (voir blocages)

## Fichiers modifiés (Sprint 6, non commités)
- `service-dons-distribution/` : `OperationService` (lecture opérations restreinte), `ReceptionService.historique` (accès contrôlé + signature avec utilisateur), `OperationReceptionController` (historique avec identité) ; tests `ChargeConcurrenceIntegrationTest`, `OperationServiceTest`/`ReceptionServiceTest`/`OperationReceptionApiIntegrationTest` alignés
- `service-audit-statistiques/` : `AuditQueryController` (rôle ADMIN exact par token) ; test `AuditQueryControllerRoleTest`
- `docs/yassir/PROGRESS.md`, `docs/yassir/sprints/sprint6-report.md`

## Tests exécutés (Sprint 6)
| Suite | Résultat |
|---|---|
| `ChargeConcurrenceIntegrationTest` (1000 dons ; course 16×40 sur 500 → 12 créées/4×409 ; réceptions 20+10+5 sur 30 → 2 créées/1×409) | OK |
| Durcissements sécurité (`OperationServiceTest`, `ReceptionServiceTest`, `OperationReceptionApiIntegrationTest`, `AuditQueryControllerRoleTest`) | OK |
| Suite complète Dons (63) | OK |
| Suite complète Audit (8) | OK |
| Angular : 31/31 (aucun changement frontend ce sprint) | OK |

## Blocages / dépendances
1. **JWT de Badr non livré** : identité transitoire via en-têtes Gateway (`X-Utilisateur-Id`, `X-Utilisateur-Roles`, `X-Structure-Id`). Côté frontend, l'intercepteur JWT collectif est encore un stub : mes services Angular n'y touchent pas ; l'équipe devra le brancher dans `app.config.ts` (`provideHttpClient(withInterceptors([jwtInterceptor]))`) et router les écrans (`app.routes.ts`).
2. **`GET /internal/besoins/{id}` modélisé mais non livré** : contrat supposé du guide global §9.
3. **Ventilations F9 par structure/région non alimentées** : les détails d'audit `RECEPTION_CONFIRMEE` ne portent ni structure ni région ; seules la ventilation par catégorie et le total sont calculés.
4. **Divergences mineures avec le référentiel** (à arbitrer en PR sur la doc) : `evenement_audit` — `source_service`/`cible_id` VARCHAR/`details` TEXT vs `service_source`/`cible_id` UUID/`details` JSONB (§7.1) ; `verrou_besoin` — `date_creation` vs `version` BIGINT (§6.5).
5. **Écart contesté** : pas d'écran d'arbitrage coordinateur (statut CONTESTEE sans résorption) — à confirmer au cahier des charges.

## Décisions prises
- Revue sécurité Sprint 6 par lecture de code des deux services : seuls les écarts prouvés ont été corrigés (2 IDOR + 1 matching de rôle) ; pas de refonte.
- Le test de charge sert les données en JDBC batch (pas 2000 requêtes HTTP) pour rester rapide et Focalisé sur les invariants de concurrence.
- Clés F9 : `QUANTITES_RECUES` et `DONS_DISTRIBUES` portent la même valeur (unités reçues).
- Recalcul F9 par reconstruction complète depuis le journal (idempotent, auto-correctif), déclenché après commit de chaque réception conforme.
- Transitions d'opération strictes (PLANIFIEE→EN_COURS→CLOTUREE), aucune réactivation (RM-09).
- Couverture reçue = cumul de toutes les confirmations du besoin (les réceptions tracées survivent aux annulations, §7.2).

## Prochaine action
Validation Yassir du Sprint 6 (commit autorisé ?) → commit du Sprint 6 → démonstration finale. Aucun commit/push sans accord explicite.
