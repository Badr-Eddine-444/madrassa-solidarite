# Audit comparatif — Guide d'intégration Yassir vs implémentation réelle (Sprints 1 à 5)

> **Rapport d'audit uniquement — aucun changement de code effectué.**
> Date : 2026-12-15 · Auteur de l'audit : AutoClaw · Périmètre audité : `service-dons-distribution/`, `service-audit-statistiques/`, écrans frontend Dons/Affectations/Réceptions/Audit/Indicateurs, `docs/yassir/`.
> Source de référence : `docs/Guide_Architecture_Integration_Yassir.pdf` (4 pages, lu intégralement).
> Interdictions respectées : aucune modification Gateway, aucune modification de fichiers de Badr, aucun changement de contrat collectif, aucun commit ni push.
>
> **Mise à jour 2026-12-15 (soir)** : les écarts P0/P1/P2 du §9 ont été corrigés dans le périmètre Yassir (voir `rapport-integration-badr-yassir.md` §§3-11) — en-têtes `X-User-*`, chemins `/api/v1/audit/**`, ingestion `/internal/audit/evenements` compatible Badr, `GET /internal/couvertures` en map, client besoins réaligné, RM-01 via `StructuresClient`, `environment.apiUrl` partout, endpoint `GET /api/v1/dons/categories`. **Cause du « HTTP 500 » vu sur /indicateurs** (constat runtime du 2026-12-15) : le `docker-compose.yml` collectif ne déclare **ni `service-dons-distribution` ni `service-audit-statistiques`** — la Gateway routait vers des services absents. Le code des deux services est correct (63+8 tests verts sur PostgreSQL réel ; endpoints testés en réel → 200). Reste à faire valider par Badr l'ajout des deux services au compose (proposition au §6 du rapport d'intégration).

---

## 0. État du dépôt au moment de l'audit (constat préalable bloquant)

**La branche est en pleine fusion avec le socle de Badr, avec 4 conflits non résolus.**

Preuves (`git status --short`, 2026-12-15) :

```
UU frontend/src/app/app.config.ts
UU frontend/src/app/app.html
UU frontend/src/app/app.routes.ts
UU frontend/src/app/app.spec.ts
```

Des marqueurs de conflit **littéraux** (`<<<<<<< HEAD` / `=======` / `>>>>>>> 3d4cd03ecae7bb58a11931471495a8cfb3fc77bb`) sont présents dans ces 4 fichiers :

- [frontend/src/app/app.routes.ts:2](<../../frontend/src/app/app.routes.ts#L2>) et ligne 106 ;
- [frontend/src/app/app.config.ts:13](<../../frontend/src/app/app.config.ts#L13>) et ligne 22 ;
- [frontend/src/app/app.html:1](<../../frontend/src/app/app.html#L1>) et ligne 17 ;
- [frontend/src/app/app.spec.ts:11, 24, 32](<../../frontend/src/app/app.spec.ts#L11>).

**Conséquence immédiate** : le frontend ne compile pas en l'état (TypeScript invalide). Le sprint 6 backend est committé (`f244f80 feat(sprint6): finalize security, concurrency and UI`), mais la fusion frontend est inachevée. C'est le **risque n°1** du projet à l'instant présent, avant tout écart de contrat.

En revanche, cette fusion change une conclusion importante : le « socle frontend » que le guide décrivait comme présent sur `develop` **existe désormais dans l'arbre de travail** (via la fusion) : `core/auth/auth.service.ts`, `jwt.interceptor.ts`, `role.guard.ts`, `core/services/api.services.ts`, header/footer, styles globaux complets (`frontend/src/styles.scss` n'est plus vide : design system `.card`, `.btn-primary`, `.badge`, `.form-field`, `.alert`…), `environment.ts` avec `apiUrl: 'http://localhost:8080/api/v1'`. Le premier audit (avant fusion) qui notait « socle absent » est donc **obsolète sur ce point**.

---

## 1. Vue d'ensemble — ports et bases de données

| Exigence du guide | Réalité | Verdict |
|---|---|---|
| Gateway :8080, utilisateurs :8081 (db 5433), besoins :8082 (db 5434), dons :8083 (db 5435), audit :8084 (db 5436) | Conforme partout | ✅ CONFORME |

Preuves :
- [service-dons-distribution/src/main/resources/application.yml:1-8](<../../service-dons-distribution/src/main/resources/application.yml#L1-L8>) : `port: 8083`, `jdbc:postgresql://localhost:5435/db_dons`.
- [service-audit-statistiques/src/main/resources/application.yml:1-8](<../../service-audit-statistiques/src/main/resources/application.yml#L1-L8>) : `port: 8084`, db 5436.
- [docker-compose.yml](../../docker-compose.yml) : 4 bases PostgreSQL 16 sur 5433-5436, services 8081/8082/8083/8084, Gateway 8080.

**Risque : aucun.** C'est le seul point 100 % conforme du guide.

---

## 2. Sécurité — identité transmise par la Gateway (écart majeur)

### 2.1 Noms d'en-têtes : `X-UserId` / `X-UserRoles` / `X-StructureId` (guide) vs `X-Utilisateur-Id` / `X-Utilisateur-Roles` / `X-Structure-Id` (implémentation)

Preuves :
- [service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/config/UtilisateurCourantArgumentResolver.java:23-26](<../../service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/config/UtilisateurCourantArgumentResolver.java#L23-L26>) :

  ```java
  public static final String HEADER_ID = "X-Utilisateur-Id";
  public static final String HEADER_ROLES = "X-Utilisateur-Roles";
  public static final String HEADER_STRUCTURE = "X-Structure-Id";
  ```

- Guide (p. 2, § Sécurité) : la Gateway décode le JWT et pose `X-UserId`, `X-UserRoles`, `X-StructureId`.
- Les tests d'intégration utilisent tous les en-têtes français (`AffectationApiIntegrationTest.java:127-128`, `DonApiIntegrationTest.java:49-50`, `ChargeConcurrenceIntegrationTest.java:226-227`, etc.).

**Analyse** : ce choix était explicitement documenté comme transitoire dès le Sprint 1 (`UtilisateurCourant.java:9-10` : « TRANSITOIRE (Sprint 1) : lue depuis les en-têtes X-Utilisateur-Id … À remplacer »). L'écart est **délibéré et documenté**, mais il devient **bloquant à l'intégration** : si la Gateway de Badr pose `X-UserId`, mes services répondront systématiquement 401 (« Identité absente »).

**⚠️ Coordination requise** : le nom d'en-tête est posé par la Gateway (fichier de Badr). **Je ne peux pas corriger ce point seul** : soit Badr confirme `X-UserId` et je renomme mes constantes + tous mes tests (périmètre : 2 constantes + ~12 fichiers de tests), soit il accepte mes noms. Décision à prendre ensemble, une seule ligne de contrat collectif.

### 2.2 Validation JWT côté services : `JWT_SECRET` non consommé dans mon périmètre

Le guide décrit : JWT HMAC-SHA256 signé par le 8081, `JWT_SECRET` partagé, validation dans chaque service.

Preuves :
- Mes deux `application.yml` n'ont **aucune** clé `jwt.secret` (dons : lignes 1-29 ; audit : lignes 1-20).
- `docker-compose.yml` : `JWT_SECRET` est bien injecté à 8081 et à la Gateway, mais **pas** à `service-dons-distribution` ni `service-audit-statistiques` (environnements lignes 77-86 et 114-119).
- L'identité reste lue depuis les en-têtes Gateway (§2.1), sans re-vérification de signature.

**Analyse** : cohérent avec l'architecture « la Gateway validerait » décrite par mes rapports de sprint, mais **non conforme** au guide qui veut une validation JWT dans chaque service (défense en profondeur). Un service exposé directement (hors Gateway) accepte aujourd'hui n'importe quel `X-Utilisateur-Id`.

**Action Sprint 6/7 (mon périmètre)** : brancher la validation HMAC (`jjwt` + `JWT_SECRET` injecté dans le compose de mes services) dans un filtre Spring des deux services, en gardant les en-têtes comme fallback pendant la transition. Impact : `pom.xml` + 1 filtre + configuration par service. **Nécessite de connaître le format exact du payload JWT de Badr** (claims) — à confirmer avec lui avant codage.

### 2.3 Authentification interne inter-services

Le guide impose des endpoints internes `internal/**` non exposés publiquement. Mes endpoints internes existent mais la restriction « non exposés par la Gateway » **dépend entièrement des routes Gateway** (fichiers de Badr) — aucun contrôle d'accès propre dans mes services. Si la Gateway expose `/**` vers les services, mes endpoints internes sont appelables publiquement. Vérification des routes Gateway **hors de mon périmètre** — à contrôler avec Badr.

---

## 3. Règle « zéro duplication DB » — RM-01 (validation structure 8081)

**Écart majeur : le contrat RM-01 (`GET http://localhost:8081/internal/structures/{id}`) n'est jamais appelé par mon périmètre.**

Preuves :
- `Grep "8081|internal/structures|structures/"` sur `service-dons-distribution/` : **aucune correspondance**. `application.yml` du service dons ne déclare que `app.besoins.base-url` et `app.audit.base-url` ([application.yml:25-29](<../../service-dons-distribution/src/main/resources/application.yml#L25-L29>)).
- Aucun client REST vers le 8081 n'existe dans le code (seuls `BesoinsClient`, `AuditEvenementPublisher`, `IndicateurPublisher`).

**Analyse** : le guide exige que le service dons valide la structure d'un donateur via le 8081 avant d'enregistrer un don. Mon implémentation fait confiance au `X-Structure-Id` de la Gateway sans re-validation. Risque fonctionnel : un don peut être rattaché à une structure non validée ou inexistante si les en-têtes sont forgés.

**Action prioritaire Sprint 6** : implémenter `StructuresClient` (8081) avec le contrat du guide `{id, nom, type?, statut?, estValidee}` — 404/503 gérés comme dans `BesoinsClient` (jamais de réponse inventée). C'est **dans mon périmètre** (côté appelant), sous réserve que Badr livre bien `GET /internal/structures/{id}`. Si son endpoint n'existe pas encore, modéliser avec fallback « échoue fermé » comme pour les dons ciblés.

---

## 4. Contrats inter-services internes (écart de chemins et de payloads)

Le guide fige 4 contrats ; mon implémentation en implémente 3 avec des **chemins `/internal/v1/…` au lieu de `/internal/…`** et des **payloads divergents**.

### 4.1 `GET /internal/besoins/{id}` (guide) vs `GET /internal/v1/besoins/{id}` (implémentation)

Preuves :
- [BesoinsClient.java:30](<../../service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/client/BesoinsClient.java#L30>) : `.uri("/internal/v1/besoins/{id}", besoinId)`.
- Guide (p. 3, § Contrats) : `GET http://localhost:8082/internal/besoins/{id}`.

**Payload divergent** — [BesoinInterne.java:10-16](<../../service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/client/BesoinInterne.java#L10-L16>) :

```java
(UUID id, UUID structureId, String categorieCode, String unite,
 int quantiteDemandee, String statut)
```

Guide : `{id, structureId, categorieId, categorieLibelle, titre, quantiteDemandee, unite, statut}`. Il me manque `categorieId`, `categorieLibelle`, `titre`.

**Risque** : à l'intégration réelle, l'appel 404 (chemin inexistant chez Badr) puis, une fois le chemin aligné, désérialisation partielle (champs manquants → null).

**⚠️ Coordination** : le chemin et le payload sont **définis par le service-besoins de Badr** (côté serveur). Mes rapports de sprint 1 et 3 documentaient déjà cet incertitude (`sprint3-report.md:55` : « contrat supposé du guide global §9 ; seul BesoinsClient/BesoinInterne changera si Badr fige d'autres noms »). Corriger **mon client** est trivial (1 fichier), mais il faut d'abord que Badr confirme le chemin et le DTO réels de son implémentation — le PDF et son code peuvent eux-mêmes diverger.

### 4.2 `GET /internal/couvertures` (guide) vs `GET /internal/v1/couvertures` (implémentation)

Preuves :
- [AffectationController.java:83](<../../service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/controller/AffectationController.java#L83>) : `@GetMapping("/internal/v1/couvertures")`.
- [CouvertureResponse.java:10-11](<../../service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/dto/CouvertureResponse.java#L10-L11>) : `{besoinId, quantiteAccepteeTotale, quantiteRecueTotale}`.

Guide : chemin `GET http://localhost:8083/internal/couvertures?besoinIds=…` et retour `[{besoinId, quantiteCouverte}]`.

**Analyse** : ici je suis **côté serveur** (Badr appelle mon endpoint). La divergence est double : le chemin (`/internal/v1/` vs `/internal/`) et le payload (je renvoie 2 quantités distinctes, le guide en veut 1 agrégée). Mon payload est **plus riche** et compatible sémantiquement (Badr peut sommer), mais il faut un accord. Deux options à arbitrer avec Badr : (a) je renomme le chemin et j'ajoute `quantiteCouverte` en champ additionnel, (b) il adapte son client. **Je peux corriger (a) seul** — c'est mon fichier — mais le chemin `/internal/couvertures` doit être validé car « collectif » dans l'esprit du guide.

### 4.3 `POST /internal/audit/evenements` (guide) vs `POST /internal/v1/evenements` (implémentation)

Preuves :
- Émetteur : [AuditEvenementPublisher.java:62](<../../service-dons-distribution/src/main/java/ma/emsi/madrassa/dons/audit/AuditEvenementPublisher.java#L62>) : `.uri("/internal/v1/evenements")`.
- Récepteur : [EvenementAuditController.java:19](<../../service-audit-statistiques/src/main/java/ma/emsi/madrassa/audit/controller/EvenementAuditController.java#L19>) : `@RequestMapping("/internal/v1/evenements")`.

**Payload divergent** — [EvenementAuditRequest.java:13-21](<../../service-audit-statistiques/src/main/java/ma/emsi/madrassa/audit/dto/EvenementAuditRequest.java#L13-L21>) : `{id, sourceService, acteurId, action, cibleType, cibleId, details, horodatage}`. Guide : `{acteurId, acteurRoles, serviceSource, action, cibleType, cibleId, details}`.

Deux écarts précis :
1. **`acteurRoles` absent** de mon contrat : le journal d'audit n'enregistre pas les rôles de l'acteur — perte d'information pour l'auditabilité exigée par le guide (F8).
2. Id `UUID` émis par l'émetteur (idempotence) : le guide ne le mentionne pas, mais mon idempotence est une **supériorité** documentée (`AuditEvenementPublisher.java:20-21`) — à conserver et proposer au guide plutôt que de supprimer.

**Action (mon périmètre, les deux côtés)** : ajouter `acteurRoles` au DTO + à l'émetteur + aligner le chemin. Faisable seul (aucun fichier de Badr), en une petite passe cohérente avec 4.2. Tests à adapter (`AuditApiIntegrationTest.java`, publisher).

### 4.4 `GET /internal/structures/{id}` (8081) — voir §3, non implémenté.

---

## 5. Socle frontend

### 5.1 `environment.apiUrl` — conforme au guide mais **non utilisé par mes services**

Le guide exige que tous les appels passent par `environment.apiUrl`.

Preuves :
- `environment.ts` / `environment.development.ts` : `apiUrl: 'http://localhost:8080/api/v1'` ✅ (existe, valeur du guide).
- **Mes** services utilisent des URLs relatives : `dons.service.ts:52` (`'/api/v1/dons'`), `affectations.service.ts:37`, `coordinateur.service.ts:40-70`, `audit.service.ts:63-69`, `receptions.service.ts` — **aucun** n'importe `environment`.
- Le socle de Badr (via fusion) l'utilise : `auth.service.ts:22`, `api.services.ts:19`, `besoin.service.ts:19`.

**Analyse** : mes URLs relatives fonctionnent en dev via `proxy.conf.json` (`/api` → `http://localhost:8080`) et en prod via nginx — mais créent **deux conventions dans le même projet** et casseraient si la Gateway était servie sur un autre origine que le frontend. Le guide est explicite.

**Action (mon périmètre)** : remplacer les littéraux `'/api/v1/…'` par `${environment.apiUrl}/…` dans mes 5 services + adapter les specs (6 fichiers de tests). Attention : `jwt.interceptor.ts:14` filtre sur `req.url.startsWith(environment.apiUrl)` — avec des URLs relatives, **mon intercepteur Bearer ne s'appliquera pas** à mes requêtes tant que je ne passe pas à `apiUrl`. Les deux corrections vont ensemble.

### 5.2 Intercepteur JWT, guards, NotificationService/ConfirmDialog

Preuves :
- [app.config.ts](<../../frontend/src/app/app.config.ts>) — **en conflit de fusion** : ma branche a `provideHttpClient()` sans intercepteur, la branche de Badr a `provideHttpClient(withInterceptors([jwtInterceptor]))`.
- Mes routes (côté HEAD du conflit) : aucun `canActivate` ; les routes de Badr (autre côté) utilisent `roleGuard` + `data.roles`.
- `NotificationService` / `ConfirmDialog` : absents de mes 6 écrans (messages inline `.alert-*` avec mes classes, compatibles avec le design system fusionné).

**Analyse** : la résolution du conflit dans `app.config.ts` devrait naturellement retenir `withInterceptors([jwtInterceptor])` (supériorité de la branche Badr, exigée par le guide). Le commentaire de ma branche expliquait que l'intercepteur était un stub à l'époque — la fusion apporte la vraie implémentation (`jwt.interceptor.ts` + spec). **Action Sprint 6** : résoudre le conflit en faveur de l'intercepteur branché ; garder mes 6 routes + navigation.

### 5.3 Conflits `app.html` et `app.routes.ts` — cœur du travail Sprint 6 immédiat

- `app.html` : ma branche = `<router-outlet />` seul ; Badr = shell complet (skip-link, header, toast-container, footer). **La version de Badr est celle du guide** (layout partagé) et mes écrans s'y intègrent sans changement. Résolution recommandée : shell de Badr + vérifier que `perimetre-nav` (ma navigation Sprint 6) ne double pas le header de Badr — probablement à retirer au profit du header commun.
- `app.routes.ts` : fusionner les deux tables — mes 6 routes (dons, affectations×3, audit, indicateurs) **+** les routes de Badr (besoins, connexion, inscription, profil, ma-structure, mes-besoins, admin/*) avec `roleGuard` + `data.roles` sur les routes qui en ont besoin côté guide. Mes écrans nécessitent des rôles : décisions/receptions (REPRESENTANT), coordinateur (COORDINATEUR), audit journal (ADMIN selon backend). Action dans mon périmètre (le fichier est partagé mais la résolution est exigée de moi par la fusion).

### 5.4 Styles globaux

`frontend/src/styles.scss` contient désormais le design system complet (issues de la fusion, côté Badr) : `.card`, `.btn-primary/.btn-secondary`, `.badge-*`, `.form-field`, `.alert-*`, `.data-table`. ✅ conforme à l'esprit du guide (classes partagées). Mes écrans doivent être vérifiés visuellement après résolution des conflits (lignes 9.1-9.3 d'`accessibilite-ui.md` déjà notées).

---

## 6. Méthode Git, CI et dépendance H2

### 6.1 CI GitHub Actions — maintenant présente (via fusion)

`.github/workflows/ci.yml` existe : build+test des 5 services (Java 21, cache Maven, JWT_SECRET de test) + build frontend (Node 22). ✅ conforme au guide côté structure. **Mais** : mon dépôt local n'a jamais eu ce fichier (ajouté `A` dans l'index par la fusion) — et **la branche distante `origin/develop` ne contient qu'un seul commit** (`e2109ca chore: initialisation du depot`), sans ci.yml ni socle. Le guide décrit un état de `develop` qui **n'existe pas encore sur le remote** ; la fusion visible ici provient donc d'un dépôt/branche de Badr non poussé (ou poussé après mon dernier fetch). À vérifier avec Badr avant tout push.

### 6.2 Dépendance H2 (scope test) — écart dans MON périmètre

Preuves :
- Guide (p. 4, § Git) : « dépendance H2 (scope test) dans les deux pom.xml pour CI GitHub Actions ».
- `grep pom.xml` : `service-besoins/pom.xml:92` et `service-utilisateurs-structures/pom.xml:92` ont `h2` (Badr ✅) ; **`service-dons-distribution/pom.xml` et `service-audit-statistiques/pom.xml` n'ont pas h2** (uniquement PostgreSQL runtime + Testcontainers, lignes 93-110).
- Mon choix était délibéré : tests d'intégration sur **PostgreSQL réel** via Testcontainers (migrations Flyway, verrous pessimistes, comportements `UNIQUE NULLS NOT DISTINCT` non reproductibles sous H2).

**Analyse** : le guide vise une CI qui ne démarre pas Docker. Or ci.yml lance `./mvnw -B test` sur mes services — **les tests Testcontainers échoueront en CI sans Docker** (GitHub Actions ubuntu-latest *supporte* Docker, donc ça passera en fait — ubuntu-latest a Docker préinstallé). Vérification : oui, `ubuntu-latest` inclut Docker ; mes tests passeront. L'écart est donc **sans conséquence pratique aujourd'hui**, mais le guide impose H2 : à arbitrer avec l'équipe (H2 = perte de fidélité des tests verrous/Flyway). **Recommandation : conserver Testcontainers, documenter l'écart et demander validation** — Docker est disponible dans la CI réelle.

### 6.3 Nommage de branche

Guide : `feature/sprint2-dons-audit-Yassir` vers develop. Réalité : branches `feature/sprint1-yassir` … `feature/sprint6-yassir` (branche courante), `main`, `yassir`. Écart cosmétique de nommage, sans impact. Aucun commit/push effectué par moi durant l'audit (interdiction respectée) ; le commit `f244f80` (sprint 6) et la fusion ont été faits par l'utilisateur.

---

## 7. Périmètre fonctionnel du guide — ce qui manque

| Fonction du guide | État | Preuve |
|---|---|---|
| Dons **matériels** ciblés / non ciblés | ✅ Livré (Sprints 1-4) | `DonApiIntegrationTest` (63 tests verts) |
| Dons **financiers** | ❌ Non implémenté | aucun modèle `MONTANT`/financier dans `db_dons` (migrations V1-V8), aucun endpoint |
| Suivi couverture don→besoin (jauge 0→30) | ✅ Livré | `/internal/v1/couvertures` + réceptions (Sprint 3-5) |
| Journal d'audit des événements | ✅ Livré | Sprint 1 + 5, ingestion idempotente |
| **Export CSV/PDF du journal** | ❌ Non implémenté | aucun endpoint d'export dans `AuditQueryController` |
| Indicateurs F9 | ✅ Livré (total + par catégorie) | Sprint 5 ; ventilations par structure/région ❌ (dépend RM-01 et détails d'événements enrichis — voir sprint5-report.md:69) |

**Action Sprint 6** : les deux manques (dons financiers, export CSV/PDF) sont dans mon périmètre et constituent les chantiers fonctionnels restants du guide. Priorité selon le guide : export CSV/PDF (auditabilité F8) avant dons financiers.

---

## 8. Test bout-en-bout exigé par le guide (p. 4)

Scénario : don → affectation besoin 30 cahiers → jauge couverture 0→30 → événement journal audit.

État : le parcours est couvert **par tests d'intégration séparés** (dons/affectations/réceptions/indicateurs, PostgreSQL réel), mais **pas par un test bout-en-bout unique** reliant les 4 services réels (il exige que le 8081 et le 8082 de Badr soient livrés et branchés). **Bloqué par les écarts §2-4** (chemins `/internal/v1`, RM-01 absent, en-têtes). C'est le **critère d'acceptation final du guide** : à reprogrammer comme test de validation d'intégration après alignement des contrats.

---

## 9. Synthèse — écarts classés par priorité

### 🔴 P0 — bloquant immédiat (avant toute chose)
1. **4 conflits de fusion non résolus** dans le frontend (marqueurs `<<<<<<<`) → l'app ne compile pas. Résolution dans mon périmètre : §5.2-5.3 ci-dessus (shell Badr + intercepteur branché + fusion des routes). Aucune coordination nécessaire — les 4 fichiers sont des points de fusion attendus.

### 🟠 P1 — coordonner avec Badr (contrats collectifs)
2. **En-têtes d'identité** `X-UserId/X-UserRoles/X-StructureId` vs mes `X-Utilisateur-…` (§2.1) — décision commune, puis changement chez moi (2 constantes + tests).
3. **Chemins internes** `/internal/…` vs `/internal/v1/…` (besoins, couvertures, audit) (§4.1-4.3) — convention unique à figer ; chez moi : 5 littéraux + 1 controller.
4. **Payloads** : `acteurRoles` manquant dans l'ingestion audit (§4.3 — corrigeable chez moi seul, mais à annoncer) ; champs `titre/categorieLibelle` du BesoinInterne (§4.1 — dépend de Badr) ; `quantiteCouverte` (§4.2 — je peux ajouter le champ, Badr adapte son lecteur).

### 🟡 P2 — dans mon périmètre, Sprint 6
5. **RM-01** : `StructuresClient` vers 8081, validation `estValidee` des structures (§3).
6. **Validation JWT** dans mes 2 services (filtre HMAC + `JWT_SECRET` au compose) (§2.2).
7. **`environment.apiUrl`** dans mes 5 services frontend + specs (§5.1).
8. **Export CSV/PDF** du journal d'audit (§7).
9. Test bout-en-bout guide p. 4 (§8) — après P1.

### 🟢 P3 — à arbitrer en équipe
10. H2 vs Testcontainers en CI (§6.2) — recommandation : garder Testcontainers (Docker dispo sur ubuntu-latest).
11. Dons financiers (§7) — chantier le plus gros, à planifier après P0-P2.
12. Nommage de branche `feature/sprint2-dons-audit-Yassir` (§6.3) — cosmétique.

---

## 10. Ce que l'audit n'a PAS trouvé d'anormal (pour mémoire)

- Ports/bases : 100 % conforme (§1).
- Idempotence des événements d'audit (id émetteur) : supériorité par rapport au guide, à conserver.
- Verrous pessimistes + test de charge 1000 dons (Sprint 6, `ChargeConcurrenceIntegrationTest`) : au-delà des exigences du guide.
- `JWT_SECRET` présent dans `.env.example` et ci.yml : conforme.
- Design system frontend complet après fusion : conforme au guide.

---

*Rapport produit le 2026-12-15. Aucun fichier de code, de configuration, de Gateway ou de contrat collectif n'a été modifié durant cet audit ; seul ce rapport a été créé. Aucun commit ni push.*
