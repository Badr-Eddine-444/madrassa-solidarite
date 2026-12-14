# Sprint 1 — Rapport de validation (Yassir)

- **Objectif** : premier backend Yassir — migrations du référentiel (`db_dons`, `db_audit`), audit minimal idempotent, API Dons (création, mes-dons, annulation, offres non ciblées) avec solde calculé, client interne vers `service-besoins`, événements d'audit.
- **Périmètre** : `service-dons-distribution/`, `service-audit-statistiques/`, `docs/yassir/`. Aucun fichier Badr, gateway ou frontend modifié. Pas de frontend ce sprint (validation Yassir : « Sprint 1 backend »).
- **Branche** : `feature/sprint1-yassir` créée depuis `yassir` (549006c) — `yassir` intacte. Aucun commit/push.

## Fonctionnalités livrées
### service-dons-distribution (8083, db_dons:5435)
- Migrations `V2__referentiel_categories.sql` (catégories normalisées RM-11, jeu de démonstration) et `V3__don.sql` (table `don`, CHECK quantités, index donateur/statut/besoin).
- `POST /api/v1/dons` (DONATEUR) : don ciblé ou non (RM-03) ; catégorie validée contre le référentiel ; si `besoinCibleId` présent, vérification via `GET /internal/v1/besoins/{id}` chez Badr (404 si introuvable, 503 si service injoignable — jamais accepté silencieusement).
- `GET /api/v1/dons/mes-dons` (DONATEUR, filtre statut, paginé) ; `GET /api/v1/dons/non-cibles` (COORDINATEUR, solde > 0).
- `POST /api/v1/dons/{id}/annulation` (DONATEUR propriétaire, motif obligatoire) : §7.2, double annulation → 409 (RM-09).
- Solde disponible calculé = `quantite_proposee − quantite_affectee` (RM-06) ; `@Version` sur Don.
- Événements d'audit `DON_PROPOSE` / `DON_ANNULE` émis après commit vers le service Audit (non bloquant, id d'événement = clé d'idempotence, guide global §9).
- Format d'erreur commun ProblemDetail (400/401/403/404/409/503).

### service-audit-statistiques (8084, db_audit:5436)
- Migration `V2__evenement_audit.sql` (table `evenement_audit`, append-only).
- `POST /internal/v1/evenements` : ingestion idempotente (même id → existant, aucune duplication, y compris en course concurrente via la PK). Aucun endpoint UPDATE/DELETE.
- `GET /api/v1/evenements` (ADMIN) : filtres action/cibleType/cibleId/acteurId/période, paginé, tri par horodatage desc.

## Fichiers modifiés
- `service-dons-distribution/` : entités `Don`, `StatutDon`, `CategorieMateriel` ; repositories ; `DonService`, `DonController` ; DTOs ; exceptions + handler ; `BesoinsClient` ; `AuditEvenementPublisher` ; config `UtilisateurCourant` (voir Décisions) ; `application.yml` (+`app.besoins.base-url`, `app.audit.base-url`) ; `pom.xml` (+Testcontainers de test, version épinglée 1.21.0 car le parent Boot 4.2 ne manage pas ces artefacts — écart constaté et corrigé dans le périmètre Yassir) ; tests `DonServiceTest`, `DonApiIntegrationTest`.
- `service-audit-statistiques/` : entité `EvenementAudit` ; `AuditService` ; `EvenementAuditController`, `AuditQueryController` ; handler d'erreurs ; `pom.xml` (même ajout tests) ; tests `AuditServiceTest`, `AuditApiIntegrationTest`.
- `docs/yassir/PROGRESS.md`, `docs/yassir/sprints/sprint1-report.md` (ce fichier).

## Tests exécutés (preuves)
| Suite | Commande | Résultat |
|---|---|---|
| `DonServiceTest` (9 tests unitaires : création, cible 404/503, catégorie inconnue, rôle 403, annulation propriétaire/tiers/double/introuvable) | `./mvnw test -Dtest=DonServiceTest` | 9/9 OK |
| `DonApiIntegrationTest` (3 tests, PostgreSQL 16 Testcontainers, migrations V1–V3 sur base vierge, `ddl-auto=validate`) | `./mvnw test -Dtest=DonApiIntegrationTest` | 3/3 OK |
| `AuditServiceTest` (2 tests : ingestion, doublon idempotent) | `./mvnw test -Dtest=AuditServiceTest` | 2/2 OK |
| `AuditApiIntegrationTest` (2 tests : double envoi → 1 ligne ; consultation 403/200 filtrée) | `./mvnw test -Dtest=AuditApiIntegrationTest` | 2/2 OK |
| Bout-en-bout manuel (vrais jars + 4 bases Docker) | démarrage 8083/8084 → `POST /api/v1/dons` → `GET /api/v1/evenements?action=DON_PROPOSE` | don créé (solde 20), événement `DON_PROPOSE` présent dans le journal ; Actuator UP ×5 services au Sprint 0 |

Correctifs appliqués pendant les tests (dans le périmètre) : suppression d'une ligne de commentaire SQL parasite en tête de `Don.java` ; imports Spring Boot 4 corrigés (`org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`, `org.testcontainers.containers.PostgreSQLContainer`) ; `RestClient.Builder` n'étant plus fourni automatiquement en Boot 4, les clients sont construits via `RestClient.create(baseUrl)`.

## Anomalies / limites restantes
1. **Identité transitoire** : faute de JWT livré par Badr, l'identité est lue des en-têtes `X-Utilisateur-Id` / `X-Utilisateur-Roles` posés par la Gateway (mécanisme local documenté dans le code). À remplacer par la validation du contrat JWT commun dès qu'il est figé — aucun autre code n'est impacté (résolution centralisée).
2. **Don ciblé** : la vérification d'existence du besoin dépend de `GET /internal/v1/besoins/{id}` (service-besoins de Badr, non encore implémenté) ; tant qu'il est injoignable, un don ciblé est refusé en 503. La compatibilité catégorie/unité don↔besoin (RM-11) sera contrôlée à la création d'affectation (Sprint 2), quand le payload du besoin sera disponible.
3. **Audit non bloquant** : un échec d'envoi est journalisé (WARN) sans bloquer le métier ; pas encore de tampon durable type outbox (§4.3 du guide de Yassir : à arbitrer avec Badr).
4. **Hors sprint** : Affectations, décisions, opérations, réceptions, couvertures, indicateurs F9, écrans Angular — sprints suivants du guide personnel.

## Décisions
- `StatutDon` limité à `PROPOSE, PARTIELLEMENT_AFFECTE, AFFECTE, PARTIELLEMENT_DISTRIBUE, DISTRIBUE, ANNULE` (§10.2) ; la décision d'acceptation/refus restera portée par `Affectation` (RM-04).
- `quantite_acceptee/affectee/recue` sont des compteurs mis à jour transactionnellement par les sprints suivants ; le solde affiché est toujours recalculé côté serveur, jamais accepté du client.

## État final
Sprint 1 backend **terminé et prouvé** (16/16 tests verts + démonstration bout-en-bout), en attente de validation Yassir avant commit. Prochain sprint : Affectations (création par le coordinateur, décision du représentant totale/partielle/refus, contrôles de quantité RM-04/RM-06) selon le planning du guide personnel.
