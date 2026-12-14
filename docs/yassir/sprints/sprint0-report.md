# Sprint 0 — Rapport de validation (Yassir)

- **Objectif** : valider le socle fourni (Sprint 0), pas de développement métier.
- **Périmètre** : audit dépôt/Git/environnement, Docker, 5 services, Angular.
- **Branche** : `yassir` (base : 549006c `chore(sprint0): init backend microservices...`, identique à `origin/yassir` et `origin/feature/sprint0-socle-badr`). Aucune branche créée, aucun commit/push.

## Environnement vérifié
| Outil | Version réelle | Attendu guide | Statut |
|---|---|---|---|
| Java | Temurin 21.0.13.1 LTS | JDK 21 min | OK |
| Git | 2.55.0.windows.3 | — | OK |
| Docker | 29.8.2 / Compose v5.6.0 | Docker Desktop WSL2 | OK |
| Node | 24.18.0 (npm 11.16.0) | 20/22 LTS mentionnés | OK en pratique : Angular 21.2 build passe |
| Spring Boot | 4.2.0 (pom.xml ×5) | 4.x | OK |
| Angular | 21.2.0 / CLI 21.2.33 | 21 | OK |
| PostgreSQL | 16.16 (conteneurs) | 16 | OK |

## Résultats
- **Docker** : `docker compose config` valide ; 4 bases `running` — db_utilisateurs:5433, db_besoins:5434, db_dons:5435, db_audit:5436. Volumes persistants présents, aucun supprimé.
- **Maven** : build des 5 projets OK (gateway, utilisateurs, besoins, dons, audit).
- **Actuator** : 8080/8081/8082/8083/8084 → `status: UP`, groupes `liveness`+`readiness`. Vérifié une 2e fois après correction pour 8083/8084.
- **Angular** : `npm ci` + `ng build` OK. Avertissement non bloquant : scripts postinstall esbuild/lmdb/msgpackr exclus par politique npm (build néanmoins réussi).
- **.env** : présent (3 lignes), ignoré par Git (`.gitignore:14`), valeurs locales préservées, `.env.example` conforme (DB_USER=madrassa).

## État du code (périmètre Yassir)
- `service-dons-distribution` (8083, db_dons:5435) : squelette uniquement — `Application.java`, dossiers vides (.gitkeep), `V1__init.sql` = `SELECT 1;`. Aucune entité/service/controller.
- `service-audit-statistiques` (8084, db_audit:5436) : idem squelette.
- `frontend/` : squelettes générés (don-list, dashboard, auth…), `app.routes.ts` vide, `core/auth` = stubs, `environment.ts` vide. Aucune logique métier.

## Corrections réalisées
- `service-dons-distribution/application.yml` : `spring.application.name` valait `service-besoins` → `service-dons-distribution`.
- `service-audit-statistiques/application.yml` : idem → `service-audit-statistiques`.
- Preuve : rebuild Maven OK + Actuator UP après correction (les logs précédents affichaient `[service-besoins]` pour les deux services).

## Anomalies / blocages
1. **`docs/` vide** (seul `.gitkeep`) : cahier des charges, guide onboarding, planning sprints, contrats API absents → backlog officiel indéductible à ce stade.
2. **Socle non intégré** : `develop` = e2109ca ; le commit socle 549006c est sur `yassir` et `feature/sprint0-socle-badr` mais pas dans `develop`. Créer `feature/sprintN-yassir` depuis `develop` livrerait un socle absent → fusion du socle dans `develop` requise (décision d'équipe, hors périmètre Yassir).
3. Node 24 vs guide (20/22 LTS) : écart constaté, sans impact observé (build OK). Aucun changement effectué.

## Décisions
- Aucun changement de version (Java/Spring/Angular/Node), aucune migration réécrite, aucun volume/docker touché destructivement.
- Aucune branche/commit/push en attente de validation.

## État final
Sprint 0 **validé fonctionnellement** (socle démarre, bases UP, actuator UP ×5, Angular build OK), sous réserve des 2 blocages ci-dessus pour démarrer le Sprint 1.
