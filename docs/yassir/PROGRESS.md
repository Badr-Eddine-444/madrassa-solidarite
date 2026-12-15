# Suivi Yassir — MadrassaSolidarité

- **Sprint courant** : Sprint 4 (Concurrence renforcée + écrans Angular dons/décisions) — implémenté et testé, en attente de validation avant commit
- **Branche courante** : `feature/sprint4-yassir` depuis `feature/sprint3-yassir` (commité par Yassir, 8898469). Aucun commit/push sur sprint4.
- **Phase courante** : Sprint 4 terminé (backend 58 + audit 5 + Angular 20 verts). Prochain : Sprint 5 écrans coordinateur/réceptions + indicateurs F9.

## Tâches terminées
- [x] Sprint 0 : audit + validation socle (`sprints/sprint0-report.md`)
- [x] Sprint 1 : Dons + Audit minimal idempotent — commité/poussé par Yassir (7805f56) (`sprints/sprint1-report.md`)
- [x] Sprint 2 : Affectations (création, décision RM-04, RM-06, RM-11, couvertures acceptées) — commité par Yassir (8614e39) (`sprints/sprint2-report.md`)
- [x] Sprint 3 : Opérations de distribution (RM-07, transitions RM-09, clôture conditionnée) + réceptions partielles/écarts (RM-08, append-only) + quantité reçue dans les couvertures + compteurs du don unifiés dans `ReceptionService.recalculerDon` (`sprints/sprint3-report.md`)
- [x] Sprint 4 : sérialisation par besoin (`verrou_besoin` V7, insertion atomique + verrou pessimiste, ordre don → besoin) + test PostgreSQL réel de double affectation simultanée (15 vs 16 sur besoin de 30 → 1×201, 1×409) ; écrans Angular dons (proposer/mes dons/annulation) et décisions (à-decider, accepter/partiel/refuser) (`sprints/sprint4-report.md`)
- [x] Tests Sprint 4 : suite complète Dons 58 + Audit 5 + Angular 20 = **83/83 verts**

## Tâches restantes
- [ ] Sprint 5 : écrans coordinateur (non-ciblés, affectations, opérations) et réceptions + indicateurs F9 (`indicateur_agregat`, vues publiques sans données personnelles) + journal d'audit admin dans l'UI
- [ ] Sprint 6 : tests de concurrence/charge (jeu ~1000 dons), sc-projects exception complets, revue sécurité, documentation finale

## Fichiers modifiés (Sprint 4, non commités)
- `service-dons-distribution/` : migration V7 `verrou_besoin`, entité + repository `VerrouBesoin`, verrou par besoin dans `AffectationService.creer`, test de concurrence réel dans `AffectationApiIntegrationTest`, mocks alignés dans `AffectationServiceTest`
- `frontend/src/app/features/dons/` : `DonsService` + écran `don-list` complet (proposition, suivi, annulation avec motif), specs
- `frontend/src/app/features/affectations/` : `AffectationsService` + écran `decisions` (à-decider, accepter/partiel/refuser), specs
- `docs/yassir/PROGRESS.md`, `docs/yassir/sprints/sprint4-report.md`

## Tests exécutés (Sprint 4)
| Suite | Résultat |
|---|---|
| `AffectationServiceTest` (20) + `AffectationApiIntegrationTest` (4, dont concurrence réelle) | OK |
| Suite complète Dons (58) | OK |
| Suite complète Audit (5) | OK |
| Angular : `ng build` OK, 20/20 tests unitaires verts (7 nouveaux dans le périmètre) | OK |

## Blocages / dépendances
1. **JWT de Badr non livré** : identité transitoire via en-têtes Gateway (`X-Utilisateur-Id`, `X-Utilisateur-Roles`, `X-Structure-Id`). Côté frontend, l'intercepteur JWT collectif est encore un stub : mes services Angular n'y touchent pas ; l'équipe devra le brancher dans `app.config.ts` (`provideHttpClient(withInterceptors([jwtInterceptor]))`) et router les écrans (`app.routes.ts`).
2. **`GET /internal/besoins/{id}` modélisé mais non livré** : contrat supposé du guide global §9.
3. **Écart contesté** : statut CONTESTEE sans clôture automatique ; pas d'écran de résolution avant le Sprint 5 (réceptions).

## Décisions prises
- Verrou par besoin local : table de contrôle `verrou_besoin` (V7), insertion idempotente `ON CONFLICT DO NOTHING` + `SELECT … FOR UPDATE` dans `AffectationService.creer`, ordre d'acquisition constant don → besoin (aucun deadlock). Aucune modification du service de Badr ni de schéma partagé.
- Les écrans Angular réutilisent les contrats existants (endpoints Sprints 1–3) sans les modifier ; erreurs affichées depuis le ProblemDetail (`detail`).
- Transitions d'opération strictes (PLANIFIEE→EN_COURS→CLOTUREE), aucune réactivation (RM-09).
- Une affectation CONTESTEE reste réceptible pour son solde.
- Couverture reçue = cumul de toutes les confirmations du besoin (les réceptions tracées survivent aux annulations, §7.2).

## Prochaine action
Validation Yassir du Sprint 4 (commit autorisé ?) → Sprint 5 écrans coordinateur/réceptions + indicateurs F9. Aucun commit/push sans accord explicite.
