# Suivi Yassir — MadrassaSolidarité

- **Sprint courant** : Sprint 1 (backend Yassir) — terminé, en attente de validation avant commit
- **Branche courante** : `feature/sprint1-yassir` depuis `yassir` (549006c, préservée intacte). Aucun commit/push.
- **Phase courante** : Sprint 1 implémenté et testé (16/16 tests verts + démo bout-en-bout). Prochain : Sprint 2 Affectations (après validation).

## Documents officiels (reçus et analysés)
Cahier des charges v1.3, Guide global, Guide de Yassir, Guide de Badr (dépendances), Référentiel des bases de données, Guide Sprint 0 détaillé, Guide Onboarding binôme — tous dans `docs/`. Synthèse : périmètre Yassir = `service-dons-distribution` (F4–F6), `service-audit-statistiques` (F7, F9), écrans Angular dons/décisions/audit/tableau de bord. Dépendances Badr : contrat JWT, `GET /internal/besoins/{id}`, `GET /internal/structures/{id}`, routes Gateway. Contrats Yassir → Badr : `POST /internal/evenements`, `GET /internal/couvertures`, écrans Angular.

## Tâches terminées
- [x] Sprint 0 : audit + validation socle (voir `sprints/sprint0-report.md`)
- [x] Sprint 1 — Dons : migrations V2 (catégories RM-11) + V3 (don), API création/mes-dons/non-cibles/annulation, solde calculé, `@Version`, client interne besoins (404/503), événements d'audit après commit
- [x] Sprint 1 — Audit : migration V2 (`evenement_audit` append-only), ingestion idempotente `POST /internal/v1/evenements`, consultation admin filtrée/paginée
- [x] Tests : 9 unitaires Dons + 3 intégration REST (Testcontainers PG16, parcours complet + 401 + 503) + 2 unitaires Audit + 2 intégration Audit = **16/16 verts**
- [x] Démonstration bout-en-bout avec les vrais jars : `POST /api/v1/dons` → événement `DON_PROPOSE` visible dans le journal d'audit

## Tâches restantes
- [ ] Sprint 2 : Affectations (création coordinateur, décision représentant totale/partielle/refus, contrôles RM-04/RM-06, compatibilité catégorie/unité RM-11 via contrat besoins)
- [ ] Sprint 3 : Opérations de distribution + confirmations de réception partielles (RM-07/RM-08) + `GET /internal/couvertures`
- [ ] Sprint 4 : Concurrence renforcée (`@Version`/verrous, test double affectation simultanée) + écrans Angular dons/décisions
- [ ] Sprint 5 : écrans coordinateur/réceptions + indicateurs F9 (`indicateur_agregat`, vues publiques sans données personnelles)
- [ ] Sprint 6 : tests de concurrence/charge, jeu de données fictif (~1000 dons), sécurisation finale

## Fichiers modifiés (Sprint 1, non commités)
- `service-dons-distribution/` : migrations V2/V3, entités, repositories, `DonService`/`DonController`, DTOs, exceptions, `BesoinsClient`, `AuditEvenementPublisher`, config identité transitoire, `application.yml`, `pom.xml` (Testcontainers), tests
- `service-audit-statistiques/` : migration V2, `EvenementAudit`, `AuditService`, contrôleurs ingestion + consultation, handler, `pom.xml`, tests
- `docs/yassir/PROGRESS.md`, `docs/yassir/sprints/sprint1-report.md`

## Tests exécutés (Sprint 1)
| Suite | Résultat |
|---|---|
| `DonServiceTest` (9) | OK |
| `DonApiIntegrationTest` (3, Testcontainers PostgreSQL 16) | OK |
| `AuditServiceTest` (2) | OK |
| `AuditApiIntegrationTest` (2) | OK |
| Bout-en-bout manuel (jars réels + Docker) | OK : don créé, `DON_PROPOSE` au journal |

## Blocages / dépendances
1. **JWT de Badr non livré** : identité transitoire via en-têtes `X-Utilisateur-Id`/`X-Utilisateur-Roles` (résolution centralisée, remplacement futur par validation JWT sans autre impact).
2. **`GET /internal/besoins/{id}` non encore exposé** par service-besoins : un don ciblé est refusé en 503 tant qu'il est injoignable (documenté, jamais accepté silencieusement) ; les dons non ciblés fonctionnent.
3. **Audit best-effort** : échec d'envoi journalisé, pas de tampon durable (outbox à arbitrer avec Badr, guide §4.3).

## Décisions prises
- Git : `feature/sprint1-yassir` depuis `yassir` ; cette branche vise `develop` en PR (le socle 549006c doit finir dans `develop` via la PR de Badr).
- `StatutDon` selon §10.2 ; décision d'acceptation portée par `Affectation` (RM-04) — Sprint 2.
- Testcontainers épinglé 1.21.0 dans les deux `pom.xml` Yassir (le parent Boot 4.2 ne manage pas ces artefacts).

## Prochaine action
Validation Yassir du Sprint 1 (commit autorisé ?) → Sprint 2 Affectations. Aucun commit/push sans accord explicite.
