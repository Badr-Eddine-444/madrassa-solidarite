# Rapport Sprint 6 — Charge + concurrence, exceptions complètes, revue sécurité, documentation finale

**Branche :** `feature/sprint6-yassir` (depuis Sprint 5, commité par Yassir). **Rien n'est commité ni poussé** — en attente de validation.

## Objectifs (planning du guide personnel, dernier sprint)
1. Tests de concurrence/charge (jeu ~1000 dons).
2. « sc-projects exception complets » — terme ambigu de mon PROGRESS.md (jamais défini dans les docs officielles lues) ; interprété comme **couverture complète des chemins d'exception** (401/403/404/409/422/400) et traité comme tel.
3. Revue sécurité.
4. Documentation finale.

## 1. Charge + concurrence (`ChargeConcurrenceIntegrationTest`, PostgreSQL réel)

- **Semage** : 1000 dons insérés en JDBC batch (rapide, focalisé sur les invariants) ; vérification `count = 1000`.
- **Course affectations (RM-06)** : 16 threads démarrés ensemble par `CountDownLatch`, chacun créant une affectation de 40 unités depuis un don distinct vers le **même besoin de 500** (640 visés) → exactement **12× HTTP 201 et 4× HTTP 409** ; somme réservée en base = 480 ≤ 500. Le verrou par besoin (Sprint 4) sérialise les réservations malgré 16 transactions simultanées.
- **Course réceptions (RM-08)** : 3 threads (20 + 10 + 5 = 35) sur une affectation acceptée de 30 → **2 créées, 1× HTTP 409** ; le cumul en base reste ≤ 30. Le verrou pessimiste sur l'affectation sérialise les confirmations.
- Toute réponse inattendue (5xx, erreur réseau) fait échouer le test (liste `erreurs` collectée, exécuteurs fermés en `finally`, attentes bornées en temps).

## 2. Revue sécurité (lecture de code des deux services)

Méthode : relecture des contrôleurs/services pour autorisations par rôle, accès par identifiant (IDOR), identités depuis le corps, secrets/données personnelles, format d'erreur.

**Trois écarts corrigés :**

1. **`GET /api/v1/affectations/{id}/receptions` était public** (IDOR : n'importe qui pouvait lire les commentaires d'écart d'autrui). `ReceptionService.historique` exige désormais l'identité et autorise : coordinateur, représentant de la structure destinataire, ou **donateur propriétaire** du don ; tout autre appelant reçoit 403. Le contrôleur passe l'utilisateur résolu par la Gateway.
2. **`GET /api/v1/operations` et `GET /api/v1/operations/{id}` sans contrôle de rôle** : un donateur pouvait lister/lire toutes les opérations. Lecture restreinte à COORDINATEUR et REPRESENTANT (403 sinon), dans `OperationService.lister/getParId`.
3. **Rôle ADMIN du journal d'audit testé en sous-chaîne** (`roles.contains("ADMIN")` acceptait `NOTADMIN`/`ADMINISTRATEUR`). `AuditQueryController.aRoleAdmin` compare désormais des **jetons séparés par virgule** (égalité stricte, insensible à la casse).

**Vérifié sans défaut** : identité jamais lue du corps (argument résolu des en-têtes Gateway) ; 401 sans en-tête d'identité (test existant) ; refus par rôle sur dons/affectations/opérations/réceptions (tests existants) ; refus croisé structure (RM-04/RM-08) ; journal d'audit ADMIN-only (403 sinon) ; indicateurs publics sans donnée personnelle ; aucun secret ni donnée nominative stockés (détails d'audit = identifiants techniques + quantités) ; erreurs format commun ProblemDetail avec `code`.

## 3. Chemins d'exception « complets »

Les suites existantes couvraient déjà 401 (identité absente), 403 (rôles/objets), 404 (don/besoin/affectation/opération introuvables), 409 (dépassements RM-06/RM-08, transitions RM-09, double décision), 422 (RM-11, refus sans motif, écart sans commentaire, affectation non acceptée), 400 (validation Bean). Le Sprint 6 ajoute les cas manquants prouvés : historique IDOR refusé (403), lectures d'opérations refusées au donateur, rôle ADMIN non exact refusé.

## 4. Tests exécutés

| Suite | Résultat |
|---|---|
| `ChargeConcurrenceIntegrationTest` (1000 dons ; 12×201/4×409 ; réceptions 2/1) | OK |
| Durcissements (`OperationServiceTest` 11, `ReceptionServiceTest` 10 dont historique contrôlé, `OperationReceptionApiIntegrationTest` 3, `AuditQueryControllerRoleTest` 2) | OK |
| Suite complète Dons `mvnw clean test` | **63/63 OK** |
| Suite complète Audit `mvnw clean test` | **8/8 OK** |
| Angular `ng test --watch=false` (inchangé ce sprint) | **31/31 OK** |

Total périmètre : **102 tests verts**.

## 5. Documentation finale

Ce rapport + `PROGRESS.md` mis à jour clôturent le planning Yassir (Sprints 0–6). Synthèse des livrables par sprint : voir `sprints/sprint0-report.md` … `sprint6-report.md`.

## 6. Limitations restantes (hors de mon périmètre ou à arbitrer)

1. **JWT de Badr non livré** : identité transitoire par en-têtes Gateway ; branchement frontend collectif (routes, `provideHttpClient` + intercepteur) toujours en stub — à faire par l'équipe.
2. **« sc-projects exception »** : terme de mon PROGRESS sans définition officielle trouvée ; traité comme couverture des chemins d'exception (voir §3). À confirmer si un autre sens était visé.
3. **Ventilations F9 par structure/région** non alimentées (les détails d'audit ne portent pas ces dimensions).
4. **Divergences mineures référentiel** à arbitrer en PR sur la doc (§7.1 audit, §6.5 `verrou_besoin`) — aucun schéma commité n'a été réécrit.
5. **Écart contesté** : pas d'écran d'arbitrage coordinateur (CONTESTEE sans résorption) — à confirmer au cahier des charges.
6. Charge mesurée en MockMvc concurrent (pas en HTTP réel multi-processus) : les invariants de concurrence DB sont prouvés ; un test de charge réseau (k6/JMeter) reste possible en démo.

## 7. Conclusion

Sprint 6 **implémenté et vérifié** : charge ~1000 dons et courses concurrentes prouvées sur PostgreSQL réel (invariants RM-06/RM-08 jamais violés), 3 écarts de sécurité corrigés et testés, documentation finale à jour. Le planning Yassir Sprints 0–6 est terminé. **En attente de validation Yassir avant commit.** Aucun commit, aucun push, aucun fichier hors périmètre modifié (`frontend/angular.json` restauré après ajout automatique de la CLI).
