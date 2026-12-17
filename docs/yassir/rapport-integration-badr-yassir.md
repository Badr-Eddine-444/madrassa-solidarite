# Rapport d'intégration Badr ↔ Yassir — MadrassaSolidarité

> **Date** : 2026-12-15 · **Branche** : `feature/sprint6-yassir` · **Aucun commit ni push effectué** (l'utilisateur gère Git).
> **Règle respectée** : zéro modification du périmètre collectif de Badr (`gateway/`, `service-utilisateurs-structures/`, `service-besoins/`, socle frontend commun). Toutes les adaptations ont été faites dans le périmètre Yassir.

---

## 1. Architecture finale

```
Angular (4200) ──http──> Gateway (8080, JwtGatewayFilter de Badr)
                             │  valider JWT → poser X-User-Id / X-User-Roles / X-Structure-Id
                             │  router /api/v1/dons|affectations|operations|receptions → 8083
                             │  router /api/v1/audit/**, /api/v1/statistiques/**       → 8084
                             │  router /api/v1/auth|utilisateurs|structures|admin      → 8081
                             │  router /api/v1/besoins|categories                      → 8082
                             └─ bloquer /internal/**
service-dons-distribution (8083, db 5435)
    ├─ GET  /internal/besoins/{id}       ← 8082 (Badr) : DTO {id, structureId, categorieId, categorieLibelle, titre, quantiteDemandee, unite, statut}
    ├─ GET  /internal/structures/{id}    ← 8081 (Badr) : RM-01, {id, nom, type, statut, validee}
    ├─ GET  /internal/couvertures        → sert à 8082 (Badr) : {besoinId → quantiteAcceptee}  [contrat réel DonsClientService]
    ├─ GET  /internal/v1/couvertures     → endpoint riche conservé (acceptée + reçue)
    └─ POST /internal/audit/evenements   → 8084 (moi) : payload compatible émetteurs 8081/8082 (entiteType/entiteId, id optionnel)
service-audit-statistiques (8084, db 5436)
    ├─ POST /internal/audit/evenements   ← tous services (Badr ET moi) ; /internal/v1/evenements conservé
    ├─ POST /internal/audit/indicateurs/recalculer ← 8083 (moi) ; /internal/v1/... conservé
    ├─ GET  /api/v1/audit/evenements     ← via Gateway (ADMIN)     [ex-/api/v1/evenements]
    └─ GET  /api/v1/audit/indicateurs    ← via Gateway (public, F9) [ex-/api/v1/indicateurs]
```

## 2. Fonctionnalités opérationnelles

- **Dons** : proposition ciblée/non ciblée (vérification du besoin réel chez 8082), annulation cascade, solde calculé serveur.
- **Affectations** : création coordinateur avec verrou pessimiste don + verrou_besoin (RM-06), **validation RM-01 de la structure destinataire** (nouveau, via 8081), compatibilité RM-11 sur libellé catégorie, résiduel besoin recalculé sous verrou.
- **Décisions** : acceptation totale/partielle/refus motivé par le représentant destinataire uniquement (RM-04).
- **Réceptions** : partielles/complètes, plafond sur quantité acceptée, historique append-only, cascade indicateurs F9 (recalcul post-commit).
- **Audit** : ingestion idempotente compatible avec les 2 émetteurs de Badr et le mien (id généré serveur si absent), journal filtré (action/cible/acteur/période) réservé ADMIN (rôle exact).
- **Frontend** : 6 écrans consommant la Gateway via `environment.apiUrl` (Bearer automatique par l'intercepteur collectif), `roleGuard` + `data.roles`, navigation isolée `perimetre-nav`, header/footer/toasts de Badr conservés.

## 3. Divergences corrigées (audit → correction)

| # | Divergence (constatée dans le code réel de Badr) | Correction (mon périmètre) |
|---|---|---|
| 1 | Gateway pose `X-User-Id`/`X-User-Roles`/`X-Structure-Id` ; mes services attendaient `X-Utilisateur-*` → 401 systématique | Constantes renommées ; anciens noms gardés en repli (migration douce des environnements) |
| 2 | Gateway ne route l'audit QUE sous `/api/v1/audit/**` ; mes endpoints étaient `/api/v1/evenements` et `/api/v1/indicateurs` (injoignables) | Déplacés vers `/api/v1/audit/evenements` et `/api/v1/audit/indicateurs` |
| 3 | 8081/8082 POSTent `/internal/audit/evenements` avec `{serviceSource, acteurId, action, entiteType, entiteId, details, horodatage}` sans `id` | DTO unifié avec alias JSON (`serviceSource`↔`sourceService`, `entiteType`↔`cibleType`, `entiteId`↔`cibleId`), `id` optionnel → généré serveur ; les deux chemins acceptés ; idempotence conservée quand l'id est fourni |
| 4 | Mon publisher audit appelait `/internal/v1/evenements` | Basculé sur `/internal/audit/evenements` |
| 5 | `DonsClientService` de Badr appelle `GET /internal/couvertures` et attend `Map<String,Integer>` | Nouvel endpoint `GET /internal/couvertures` retournant `{besoinId → quantité acceptée}` (jauge = accepté, scénario guide « affectation → jauge 0→30 ») ; endpoint riche conservé |
| 6 | Mon `BesoinsClient` appelait `/internal/v1/besoins/{id}` avec DTO `categorieCode` ; le contrat réel expose `/internal/besoins/{id}` + `categorieId/categorieLibelle/titre` | Client réaligné ; RM-11 compare désormais le **libellé** du besoin au libellé officiel de mon référentiel (joint code↔libellé) |
| 7 | RM-01 jamais appelé (aucune validation structure) | Nouveau `StructuresClient` (8081) : structure inexistante/non validée → 422, service injoignable → 503 (échoue fermé, jamais silencieux) |
| 8 | Mes services Angular en URLs relatives → jamais de `Authorization: Bearer` (l'intercepteur collectif filtre sur `startsWith(environment.apiUrl)`) → 401 via Gateway | Les 5 services passés à `${environment.apiUrl}/…` ; 6 specs adaptées |
| 9 | `IndicateurPublisher` appelait `/internal/v1/indicateurs/recalculer` | Basculé sur `/internal/audit/indicateurs/recalculer` |
| 10 | Mes routes sans `data.roles` | `roles` ajoutées (REPRESENTANT / COORDINATEUR / ADMIN), backend reste source de vérité |

## 4. Liste exacte des fichiers modifiés

**Backend `service-dons-distribution/` (main)** : `config/UtilisateurCourantArgumentResolver.java`, `config/UtilisateurCourant.java`, `client/BesoinInterne.java`, `client/BesoinsClient.java`, **`client/StructuresClient.java` (nouveau)**, **`client/StructureInterne.java` (nouveau)**, `service/AffectationService.java`, `controller/AffectationController.java`, `audit/AuditEvenementPublisher.java`, `audit/IndicateurPublisher.java`, `resources/application.yml` (+`app.structures.base-url`).
**Backend `service-dons-distribution/` (test)** : `AffectationApiIntegrationTest.java`, `OperationReceptionApiIntegrationTest.java`, `ChargeConcurrenceIntegrationTest.java`, `DonApiIntegrationTest.java`, `service/AffectationServiceTest.java` (stubs faux 8082 réalignés sur le contrat réel + faux 8081 RM-01 + en-têtes `X-User-*`).
**Backend `service-audit-statistiques/` (main)** : `dto/EvenementAuditRequest.java`, `service/AuditService.java`, `controller/EvenementAuditController.java`, `controller/AuditQueryController.java`, `controller/IndicateurController.java`. **(test)** : `AuditApiIntegrationTest.java`, `IndicateurApiIntegrationTest.java`.
**Frontend** : `app.routes.ts` (+`data.roles`), `features/dons/dons.service.ts`(+spec), `features/affectations/affectations.service.ts`(+spec), `coordinateur.service.ts`(+spec), `receptions.service.ts`(+spec), `features/audit/audit.service.ts`(+spec), `features/dons/don-list/don-list.spec.ts`.
**Documentation** : `docs/yassir/audit-comparatif-guide-implementation.md` (audit préalable), ce rapport.

**Fichiers collectifs laissés intacts** : `gateway/**`, `service-utilisateurs-structures/**`, `service-besoins/**`, `docker-compose.yml`, `.github/workflows/ci.yml`, `frontend/src/app/core/**`, `frontend/src/app/shared/**`, header/footer, tous les écrans de Badr.

## 5. Tests exécutés et résultats (réels)

| Suite | Résultat |
|---|---|
| `service-dons-distribution` `mvnw test` (Testcontainers PostgreSQL 16 réel) | **63 tests, 0 échec, 0 erreur** (dont charge 1000 dons : 12×201 / 4×409, somme 480 ≤ 500) |
| `service-audit-statistiques` `mvnw test` (Testcontainers PostgreSQL 16 réel) | **8 tests, 0 échec, 0 erreur** (ingestion idempotente + consultation) |
| Angular `ng test --watch=false` | **27 fichiers, 45 tests, 0 échec** |
| Angular `ng build` (production) | **Succès** — bundle initial 378 kB (97,7 kB transfert estimé) |

Corrections itératives faites pendant les tests : accolade orpheline dans `AffectationService` (compile), cast `long→int` dans `couverturesCarte`, `CategorieMateriel` sans builder Lombok (setters), template strings accidentelles dans `coordinateur.service.ts` (4 échecs puis corrigés).

## 6. Problèmes résiduels / limites techniques

1. **Validation JWT absente de mes 2 services** : ils font confiance aux en-têtes posés par la Gateway (qui neutralise les en-têtes entrants et valide le JWT). Un accès direct 8083/8084 contournant la Gateway accepterait des identités forgées. Solution proposée : répliquer `JwtAuthenticationFilter` de Badr dans mes services — non fait car cela duplique une brique collective (à arbitrer en équipe : soit migration des 2 services sous le même pattern, soit confiance réseau).
2. **Sémantique « quantiteCouverte »** : implémentée = quantité **acceptée** (décisions). Si Badr attend acceptée+reçue, changer `couverturesCarte` (1 ligne) — à confirmer avec lui.
3. **RM-11 par libellé** : la comparaison est insensible à la casse ; si le référentiel de Badr diverge sur les libellés (« Matériel informatique » vs « Materiel informatique »), un mapping code↔categorieId sera nécessaire (mon référentiel V2 est ajustable).
4. **Endpoint interne recalcul indicateurs** : chemin `/internal/audit/indicateurs/recalculer` — Badr n'y touche pas (seul mon service l'appelle), aucun conflit.
5. **H2/CI** : mes tests utilisent Testcontainers (Docker disponible sur `ubuntu-latest` → CI verte). Écart assumé avec le guide (fidélité PostgreSQL > H2).
6. **Dons financiers et export CSV/PDF** : non implémentés (hors intégration, chantiers fonctionnels restants).

## 7. Endpoints de mes deux services (référence)

**service-dons-distribution (8083) — publics via Gateway** :
- `POST /api/v1/dons` (DONATEUR) ; `GET /api/v1/dons/mes-dons` (DONATEUR) ; `POST /api/v1/dons/{id}/annulation` (DONATEUR) ; `GET /api/v1/dons/non-cibles` (COORDINATEUR)
- `POST /api/v1/affectations` (COORDINATEUR) ; `GET /api/v1/affectations/a-decider` (REPRESENTANT) ; `GET /api/v1/affectations/disponibles` (COORDINATEUR) ; `GET /api/v1/affectations/mes-affectations` (REPRESENTANT) ; `POST /api/v1/affectations/{id}/decision` (REPRESENTANT destinataire)
- `POST /api/v1/operations` / `GET /api/v1/operations` / `GET /api/v1/operations/{id}` (COORDINATEUR) ; `PUT /api/v1/operations/{id}/statut` (COORDINATEUR) ; `POST /api/v1/operations/{id}/affectations` (COORDINATEUR)
- `POST /api/v1/affectations/{id}/receptions` (REPRESENTANT destinataire) ; `GET /api/v1/affectations/{id}/receptions`

**Internes (réseau inter-services uniquement, Gateway refuse `/internal/**`)** :
- `GET /internal/couvertures?besoinIds=…` (consommé par 8082) ; `GET /internal/v1/couvertures` (riche) ; `GET /internal/besoins/{id}` et `GET /internal/structures/{id}` (consommés chez Badr) ; `POST /internal/audit/evenements` (vers 8084)

**service-audit-statistiques (8084)** :
- `GET /api/v1/audit/evenements?action=&cibleType=&cibleId=&acteurId=&debut=&fin=&page=&taille=` (ADMIN)
- `GET /api/v1/audit/indicateurs?cle=` (public, F9 : `QUANTITES_RECUES`, `DONS_DISTRIBUES`, …)
- `POST /internal/audit/evenements` (ingestion, idempotence si id fourni) ; `POST /internal/audit/indicateurs/recalculer` (8083)

## 8. Instructions de lancement

```bash
cp .env.example .env   # DB_USER, DB_PASSWORD, JWT_SECRET
docker compose up -d --build   # 4 bases + 4 services + gateway + frontend
# ou en dev :
# backend : cd service-dons-distribution && ./mvnw spring-boot:run  (idem audit)
# frontend : cd frontend && npm start   (proxy /api → :8080 ; apiUrl directe vers :8080)
```

Parcours de démonstration jury (test bout-en-bout du guide) : donateur crée un don 20 cahiers → coordinateur affecte 15 au besoin « 30 cahiers » (structure validée RM-01, jauge couverture 0→15 chez Badr via `/internal/couvertures`) → représentant accepte puis confirme réception 15 → événement audit visible dans `/api/v1/audit/evenements` → indicateur `QUANTITES_RECUES=15`.

## 9. Recommandations de déploiement / Pull Request

1. **Faire relire par Badr** les 3 points de contrat que j'ai adaptés chez moi : (a) `POST /internal/audit/evenements` — son payload passe tel quel ; (b) `GET /internal/couvertures` — sémantique « quantité acceptée » ; (c) `GET /internal/besoins/{id}` consommé avec `categorieLibelle`.
2. PR `feature/sprint6-yassir` → `develop` : inclure le backend, le frontend et `docs/yassir/` ; **ne pas inclure** les PDF/Word de référence (`docs/Guide_*.pdf` non suivi).
3. Après fusion : poser `JWT_SECRET` dans l'environnement des services 8083/8084 si la validation JWT côté services est adoptée (résiduel n°1).
4. CI : aucune action requise (Testcontainers OK sur `ubuntu-latest`) ; surveiller le temps de build (test de charge ≈ 2 min).

---

## 10. Harmonisation navigation & UI (2026-12-15, deuxième passe)

**Problème signalé** : connecté en `REPRESENTANT` sans structure, les modules Yassir n'étaient accessibles que par URL manuelle, et les écrans utilisaient des styles maison (`.alerte`, tableaux nus `#ddd`, boutons par défaut, bandeau bleu `#1a4fa0`) au lieu du design system collectif.

**Corrections dans mon périmètre** (Header de Badr inchangé, aucun fichier collectif touché) :

- `perimetre-nav` : transformé en navigation **filtrée par rôle**, affichée globalement sous le Header de Badr (insertion additive dans `app.html`) — les 6 écrans ne le dupliquent plus (retiré de leurs templates). Style aligné sur les tokens `--color-*` du design system.
- `app.routes.ts` : `data.roles` complétées pour `/dons` (DONATEUR/ADMIN, aligné sur le backend `DonService`).
- Écrans Décisions/Réceptions : message explicite « Aucune structure bénéficiaire… » (même pattern que `mes-besoins.html` de Badr) avec lien vers `/ma-structure`; aucun appel API inutile quand la structure manque. Le rattachement relève de Badr (page Ma structure + validation ADMIN) — aucune structure fictive créée.
- Les 6 écrans réécrits avec les classes collectives (`card`, `btn-primary/secondary/danger`, `badge-*`, `form-field`, `alert-*`, `data-table`, `table-wrapper`, `page-header`) ; KPI F9 en cartes (aucune donnée inventée : valeurs réelles de l'API).
- Tests : `perimetre-nav.spec.ts` avec 3 cas (non authentifié → seul `/indicateurs` ; REPRESENTANT → Décider+Réceptions ; ADMIN → tout) ; suite complète **46 tests verts**, `ng build` production **succès**.

**Rôles autorisés par page** (backend = source de vérité, guard = confort) :

| Page | Rôles (backend) | Rôles (route/nav) |
|---|---|---|
| /dons | DONATEUR | DONATEUR, ADMIN |
| /affectations/decider | REPRESENTANT | REPRESENTANT, ADMIN |
| /affectations/coordinateur | COORDINATEUR | COORDINATEUR, ADMIN |
| /affectations/receptions | REPRESENTANT | REPRESENTANT, ADMIN |
| /audit | ADMIN (journal) | ADMIN |
| /indicateurs | public | tout authentifié |

**Reste à résoudre (hors de mon périmètre)** : rattacher le compte de démonstration à une structure validée (page Ma structure de Badr, action ADMIN) pour exercer Décider/Réceptions en démo ; éventuellement ajouter mes liens dans le Header de Badr (décision collective — le bandeau isolé rend la même expérience sans y toucher).

---

## 11. Refinement Mes dons & Indicateurs (2026-12-15, troisième passe)

### Diagnostic « Erreur HTTP 500 » sur /indicateurs — cause exacte

Analyse complète (§3 de la mission) :

1. Angular appelle `${environment.apiUrl}/audit/indicateurs` → Gateway `:8080/api/v1/audit/indicateurs` → routé vers `:8084` (route Gateway `/api/v1/audit/**` présente).
2. Controller/service/repository audit : corrects — les tests d'intégration (Testcontainers PostgreSQL réel) passent, y compris l'upsert.
3. **Constat runtime (curl réel)** : `docker ps` ne listait **ni `service-dons-distribution` ni `service-audit-statistiques`** — le `docker-compose.yml` collectif **ne déclare pas ces deux services** (seuls 8081/8082/gateway/frontend + 4 bases tournent). La Gateway, recevant une connexion refusée vers 8084, répondait 500 à l'écran.
4. **Test direct après démarrage local** (`./mvnw spring-boot:run`, DB réelle `db_audit` du compose) : `GET http://localhost:8084/api/v1/audit/indicateurs` → **200 `[]`** (table vide : état vide réel) ; `POST /internal/audit/indicateurs/recalculer` → **200 `{lignesRecalculees:4}`** et indicateurs réels (`DONS_PROPOSES=1`, ventilation `CAHIERS=1`, totaux reçus/distribués à 0) — **aucun chiffre inventé**.
5. Via Gateway sans token : **401 propre** (le filtre JWT de Badr exige un Bearer sur `/api/v1/**` hors routes publiques — comportement collectif, inchangé ; avec un token valide d'utilisateur connecté, la requête passe).

**Correction dans mon périmètre** : le compose est collectif (non modifié) — la proposition d'ajout des deux services est documentée au §9 ci-dessus et doit être validée par Badr. Côté code mien : handler d'exception générique côté audit (ProblemDetail 500 explicite + log, au lieu d'une stack trace nue) et indicateur réel supplémentaire `DONS_PROPOSES` (journal `DON_PROPOSE`, total + par catégorie).

### Améliorations réalisées

- **Mes dons** : carte formulaire `Proposer un don` avec icône, descriptions contextuelles sous chaque champ, astérisques de champs obligatoires, validation instantanée (`aria-invalid`, message groupé à l'envoi), **catégorie en select alimenté par le vrai référentiel** (nouvel endpoint `GET /api/v1/dons/categories` dans mon service), **unité préremplie** depuis `uniteReference` de la catégorie choisie, quantité bornée (`min=1`, `step=1`), **besoin ciblé en select alimenté par les besoins publiés réels** (via Gateway, format Page Spring de Badr décodé proprement), état descriptif en textarea avec aide, bouton principal avec état « Envoi en cours… » (`aria-busy`) et message de succès explicite. Aucune fonctionnalité métier supprimée.
- **Indicateurs** : refonte en tableau de bord — 3 cartes KPI (Dons proposés / Quantités reçues / Dons distribués, totaux réels), barres de répartition par catégorie (données réelles, largeur proportionnelle, labels ARIA), date de dernière actualisation, bouton « Actualiser », erreur affichée proprement **avec bouton Réessayer** (jamais masquée), état vide professionnel, limite structure/région explicitement affichée, tableau de détail conservé.
- **Navigation** : le bandeau isolé (tokens DS, états hover/focus/actif via `routerLinkActive`) est inchangé fonctionnellement et déjà global.

### Vérifications réelles

| Suite | Résultat |
|---|---|
| `service-dons-distribution` `mvnw test` (PostgreSQL réel) | **63 tests, 0 échec** |
| `service-audit-statistiques` `mvnw test` (PostgreSQL réel) | **8 tests, 0 échec** |
| Angular `ng test --watch=false` | **46 tests verts** |
| Angular `ng build` production | **Succès** |
| `GET :8084/api/v1/audit/indicateurs` (service réel, DB du compose) | **200**, `[]` puis 4 indicateurs réels après recalcul |
| `GET :8083/api/v1/dons/categories` (service réel) | **200**, 5 catégories ordonnées (Cahiers, Cartables, Livres, Matériel informatique, Stylos) |
| `GET :8080/api/v1/audit/indicateurs` via Gateway (sans token) | **401 propre** (plus de 500 : le routing fonctionne quand le service tourne) |

### Problèmes restant à résoudre

1. **`docker-compose.yml` ne déclare pas les services 8083/8084** (fichier collectif) — proposition : ajouter `service-dons-distribution` (build, env `DB_*`, `BESOINS_BASE_URL=http://service-besoins:8082`, `AUDIT_BASE_URL=http://service-audit-statistiques:8084`, `depends_on: db-dons healthy`) et `service-audit-statistiques` (idem, `depends_on: db-audit healthy`), sur le modèle des services 8081/8082. À valider par Badr avant merge.
2. La Gateway exige un JWT sur `/api/v1/audit/indicateurs` alors que la page est documentée « publique » : si Badr veut le F9 **vraiment public**, la route doit être ajoutée aux routes publiques de son filtre (`isPublicRoute`) — décision collective, non modifiée ici. En attendant, la page fonctionne pour tout utilisateur connecté.
3. Ventilation F9 par structure/région toujours non alimentée (limite affichée dans l'UI).
