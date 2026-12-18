# MadrassaSolidarité — Présentation détaillée du projet

> **Projet** : MadrassaSolidarité · PFA 5IIR — EMSI Rabat
> **Équipe** : Badr Eddine Khallouki (Gateway, Utilisateurs & Structures, Besoins) · Yassir Addaoui (Dons & Distribution, Audit & Statistiques)
> **Dernière mise à jour** : 2026-12-18 · Branche `feature/yassir-final-version`

---

## 1. Description détaillée du projet

### 1.1 Contexte et objectif

MadrassaSolidarité est une **plateforme web de solidarité scolaire** destinée à mettre en relation, d'un côté, des **donateurs** (particuliers, entreprises, associations) qui proposent du matériel (cahiers, livres, matériel informatique, mobilier…) et, de l'autre, des **structures bénéficiaires** (écoles et associations) qui déclarent leurs besoins.

Le cœur du problème que la plateforme résout est le **cloisonnement entre l'offre et la demande** : les dons arrivent rarement là où le besoin est réel, prioritaire et vérifiable. MadrassaSolidarité organise donc un **circuit complet et traçable** :

1. Une structure bénéficiaire s'inscrit, est **validée par un administrateur**, puis publie ses **besoins** (catégorie, quantité, unité, priorité, région).
2. Un donateur **propose un don**, ciblé sur un besoin précis ou non ciblé (laissé à l'appréciation de la plateforme).
3. Un **coordinateur** rapproche les dons des besoins en créant des **affectations** (don + besoin), dans le respect des règles métier (compatibilité de catégorie, structure destinataire validée, quantités).
4. Le **représentant** de la structure bénéficiaire **décide** de chaque affectation qui lui est destinée : acceptation totale, acceptation partielle, ou refus motivé.
5. Les affectations acceptées sont regroupées en **opérations de distribution** (planification → exécution → clôture).
6. Le représentant **confirme les réceptions** (partielles ou complètes), avec un historique inaltérable.
7. Chaque étape alimente un **journal d'audit** et des **indicateurs publics** (F9) : quantités reçues, dons distribués.

### 1.2 Les trois promesses de la plateforme

- **Traçabilité de bout en bout** : chaque action métier (création, décision, réception, annulation) produit un événement d'audit horodaté, consultable par l'administrateur.
- **Étanchéité des rôles (RBAC)** : chaque acteur ne voit et ne fait que ce que son rôle autorise ; le backend est la source de vérité (401/403 réels), le frontend n'adapte que la navigation.
- **Robustesse sous charge** : les affectations concurrentes sur un même besoin sont sérialisées par verrouillage pessimiste (`verrou_besoin`) — le dépassement de quantité est impossible, même avec des requêtes simultanées (prouvé par tests de charge : 16 threads × 40 affectations sur un besoin de 500 → 12 créées, 4 rejetées en 409, somme réservée ≤ 500).

### 1.3 Type d'architecture

Application **microservices** containerisée :

- **1 frontend** Angular (SPA) servi par Nginx ;
- **1 API Gateway** Spring Cloud (point d'entrée unique, validation JWT, routage, protection des routes internes) ;
- **4 microservices** Spring Boot, chacun avec **sa propre base PostgreSQL** (pattern *database per service*) ;
- communication inter-services par **appels REST internes** (`/internal/**`, inaccessibles depuis l'extérieur) ;
- **JWT signé avec secret partagé** (HS256) pour l'authentification Stateless.

---

## 2. Structure du projet

### 2.1 Arborescence générale

```
madrassa-solidarite/
├── gateway/                          # API Gateway (port 8080) — périmètre Badr
│   └── src/main/java/ma/emsi/madrassa/gateway/
│       ├── GatewayApplication.java
│       └── config/                   # JwtGatewayFilter, JwtValidationService,
│                                     # GatewayConfig, HeaderMapRequestWrapper
│
├── service-utilisateurs-structures/  # Microservice 8081 — périmètre Badr
│   └── src/main/java/ma/emsi/madrassa/utilisateurs/
│       ├── controller/               # AuthController, AdminController, StructureController,
│       │                             # UtilisateurController, InternalStructureController
│       ├── service/                  # AuthService, JwtService, AdminService,
│       │                             # StructureService, UtilisateurService, AuditClientService
│       ├── entity/                   # Utilisateur, Role/RoleCode, StructureBeneficiaire,
│       │                             # TypeStructure, StatutStructure, StatutUtilisateur
│       ├── repository/ dto/ mapper/ exception/ config/
│   └── src/main/resources/db/migration/   # Flyway (schéma utilisateurs)
│
├── service-besoins/                  # Microservice 8082 — périmètre Badr
│   └── src/main/java/ma/emsi/madrassa/besoins/
│       ├── controller/               # BesoinController, CategorieController, InternalBesoinController
│       ├── service/                  # BesoinService + clients (Structure, Dons, Audit, JwtValidation)
│       ├── entity/                   # Besoin, CategorieMateriel, StatutBesoin,
│       │                             # PrioriteBesoin, EtatCouverture
│       ├── repository/ dto/ mapper/ exception/ config/
│   └── src/main/resources/db/migration/
│
├── service-dons-distribution/        # Microservice 8083 — périmètre Yassir
│   └── src/main/java/ma/emsi/madrassa/dons/
│       ├── controller/               # DonController, AffectationController, OperationReceptionController
│       ├── service/                  # DonService, AffectationService, OperationService, ReceptionService
│       ├── entity/                   # Don, Affectation, OperationDistribution,
│       │                             # ConfirmationReception, VerrouBesoin, CategorieMateriel
│       │                             # + enums StatutDon, StatutAffectation, DecisionAffectation, StatutOperation
│       ├── client/                   # BesoinsClient, StructuresClient (RM-01, RM-11)
│       ├── audit/                    # AuditEvenementPublisher, IndicateurPublisher
│       ├── config/                   # UtilisateurCourant / ArgumentResolver (en-têtes X-User-*)
│       └── repository/ dto/ exception/
│
├── service-audit-statistiques/       # Microservice 8084 — périmètre Yassir
│   └── src/main/java/ma/emsi/madrassa/audit/
│       ├── controller/               # EvenementAuditController (ingestion),
│       │                             # AuditQueryController (journal, ADMIN), IndicateurController (F9)
│       ├── service/                  # AuditService (ingestion idempotente), IndicateurService (recalcul)
│       └── entity/                   # EvenementAudit, IndicateurAgregat
│
├── frontend/                         # Angular 21 (port 4200) — design system collectif
│   └── src/app/
│       ├── core/
│       │   ├── auth/                 # auth.service, jwt-interceptor, role-guard
│       │   ├── layout/               # header, footer (collectifs)
│       │   ├── models/ services/
│       ├── features/
│       │   ├── auth/                 # login, register (collectifs)
│       │   ├── besoins/              # besoin-list (catalogue public), mes-besoins
│       │   ├── structures/           # ma-structure
│       │   ├── profil/               # profil
│       │   ├── admin/                # structures (validation), utilisateurs
│       │   ├── dons/                 # don-list (proposer, mes dons, annulation)
│       │   ├── affectations/         # decisions, receptions, coordinateur (console)
│       │   ├── audit/                # journal (admin), indicateurs-publics (F9)
│       │   └── navigation/           # perimetre-nav (bandeau filtré par rôle)
│       └── shared/                   # confirm-dialog, toast-container, not-found, notification.service
│
├── docs/
│   ├── *.pdf / *.docx                # Référentiels, guides, cahier des charges (source)
│   └── yassir/                       # Suivi de sprints, matrice RBAC, rapports d'intégration
│
├── docker-compose.yml                # Stack complète (4 bases + 4 services + gateway + frontend)
├── docker-compose.yassir.yml         # Override : ajoute les services 8083/8084 au compose
├── .env                              # DB_USER, DB_PASSWORD, JWT_SECRET (jamais versionné)
├── .github/workflows/ci.yml          # CI GitHub Actions (tests backend + build frontend)
└── e2e-parcours.mjs                  # Script E2E de démonstration (parcours complet)
```

### 2.2 Convention interne d'un microservice

Chaque microservice suit la même organisation en couches :

| Paquet | Contenu |
|---|---|
| `controller` | Endpoints REST (publics via Gateway `/api/v1/**`, internes `/internal/**`) |
| `service` | Logique métier, règles RM-xx, appels inter-services (clients) |
| `repository` | Accès données Spring Data JPA |
| `entity` | Entités JPA + énumérations de statuts |
| `dto` | Objets d'entrée/sortie, validation Jakarta Bean Validation |
| `mapper` | Conversion entité ↔ DTO |
| `exception` | Exceptions métier typées + `GlobalExceptionHandler` (**ProblemDetail RFC 7807**) |
| `config` | Sécurité JWT, filtres, configuration Spring |
| `db/migration` | Migrations **Flyway** versionnées (`V1__init.sql`, …) |

### 2.3 Ports et bases de données

| Composant | Port HTTP | Base PostgreSQL | Port exposé |
|---|---|---|---|
| Frontend Angular (Nginx) | 4200 | — | — |
| **API Gateway** | **8080** | — | point d'entrée unique |
| service-utilisateurs-structures | 8081 | `db_utilisateurs` | 5433 |
| service-besoins | 8082 | `db_besoins` | 5434 |
| service-dons-distribution | 8083 | `db_dons` | 5435 |
| service-audit-statistiques | 8084 | `db_audit` | 5436 |

### 2.4 Stack technique

| Domaine | Technologies |
|---|---|
| Backend | Java 21, Spring Boot 3, Spring Cloud Gateway (WebMVC), Spring Data JPA, Flyway, Maven Wrapper |
| Base de données | PostgreSQL 16 (une base par service), Testcontainers pour les tests d'intégration |
| Frontend | Angular 21 (composants standalone), RxJS, TypeScript 5.9, SCSS, Vitest |
| Sécurité | JWT HS256 à secret partagé, filtre Gateway + filtres par service, RBAC |
| Conteneurisation | Docker, Docker Compose (healthchecks `pg_isready`, `depends_on` conditionnels) |
| Qualité | CI GitHub Actions (tests Maven des 5 modules + build Angular), ProblemDetail RFC 7807 |
| Tests | JUnit 5, Testcontainers (PostgreSQL réel), tests de charge/concurrence, Vitest (frontend) |

---

## 3. Fonctionnalités

### 3.1 Authentification et comptes (8081)

- **Inscription** : création de compte avec rôle choisi (`DONATEUR` ou `REPRESENTANT`). L'auto-attribution du rôle `ADMIN` est **rejetée** (403) — un administrateur ne peut pas se créer lui-même.
- **Connexion** : délivrance d'un JWT signé (claims : `sub` UUID, `email`, `roles[]`, `structureId`, `exp`).
- **Profil** : consultation et modification de ses informations.
- **Gestion par l'ADMIN** : liste des utilisateurs, modification des rôles, suspension de compte.
- Mots de passe stockés **hachés** (jamais en clair).

### 3.2 Structures bénéficiaires (8081)

- Création/rattachement d'une structure (`ECOLE` ou `ASSOCIATION`) par un représentant : nom, type, région, ville, contact.
- Cycle de vie : `EN_ATTENTE` → `VALIDEE` / `REFUSEE` (motif) → `SUSPENDUE` possible.
- **Validation administrative** : seul l'ADMIN valide, refuse (motif obligatoire) ou suspend une structure.
- Une structure **validée** est la condition RM-01 pour publier des besoins et recevoir des affectations.

### 3.3 Besoins (8082)

- **Création / modification / publication** de besoins par le représentant d'une structure validée : titre, catégorie, quantité demandée, unité, priorité (`BASSE`, `NORMALE`, `HAUTE`, `URGENTE`), région.
- Cycle de vie : `BROUILLON` → `PUBLIE` → `CLOTURE` / `ANNULE`.
- **Catalogue public** des besoins publiés, avec filtres par **catégorie, région et priorité**.
- **Jauge de couverture** par besoin : `NON_COUVERT` / `PARTIELLEMENT_COUVERT` / `COUVERT`, alimentée par les affectations acceptées (via `/internal/couvertures` du service dons).
- Référentiel des **catégories de matériel** (libellé officiel + unité par défaut), utilisé pour la compatibilité RM-11.
- Endpoint interne `GET /internal/besoins/{id}` consommé par le service dons.

### 3.4 Dons (8083)

- **Proposer un don**, ciblé sur un besoin publié (vérification réelle chez 8082) ou **non ciblé** (mis à disposition du coordinateur).
- Solde disponible calculé **côté serveur** (quantité − affectations − annulations).
- **Mes dons** : liste des dons du donateur connecté.
- **Annulation motivée** : l'annulation d'un don exige un motif (RM-07) et cascade sur les affectations liées.
- Statuts : `PROPOSE` → `PARTIELLEMENT_AFFECTE` → `AFFECTE` → `PARTIELLEMENT_DISTRIBUE` → `DISTRIBUE`, ou `ANNULE`.

### 3.5 Affectations (8083)

- **Création par le coordinateur** d'un rapprochement don ↔ besoin, avec :
  - **RM-01** : la structure destinataire doit être validée (appel réel à 8081, échec fermé en 503 si injoignable) ;
  - **RM-11** : compatibilité de catégorie don ↔ besoin, comparée au **libellé officiel** du référentiel ;
  - **RM-06** : sérialisation par **verrou pessimiste** sur le don + table `verrou_besoin` (insertion atomique) → une affectation concurrente excédant le résiduel est rejetée en **409**.
- **Décision par le représentant destinataire uniquement** (RM-04) : acceptation totale, acceptation **partielle** (quantité réduite), ou refus — **motif obligatoire** en cas de refus. Un coordinateur qui tente de décider reçoit `403 ACCES_REFUSE`.
- Statuts d'affectation : `PROPOSEE`, `ACCEPTEE`, `PARTIELLEMENT_ACCEPTEE`, `REFUSEE`, puis en exécution `EN_COLLECTE`, `PARTIELLEMENT_RECUE`, `RECUE`, `CONTESTEE`, `ANNULEE`.
- Vues **coordinateur** : affectations non ciblées, disponibles, supervision ; vues **représentant** : à décider, mes affectations.

### 3.6 Opérations de distribution et réceptions (8083)

- **Opérations de distribution** pilotées par le coordinateur : regroupement d'affectations acceptées, transitions strictes `PLANIFIEE → EN_COURS → CLOTUREE` (RM-09, aucune réactivation), clôture conditionnée.
- **Réceptions** confirmées par le représentant destinataire **seulement** (RM-08) : partielles ou complètes, **plafonnées** à la quantité acceptée (dépassement → **409**), historique **append-only** (les réceptions tracées survivent aux annulations).
- Recalcul unifié des compteurs du don après chaque réception (`ReceptionService.recalculerDon`).

### 3.7 Audit et indicateurs (8084)

- **Ingestion idempotente** des événements d'audit (`POST /internal/audit/evenements`) émis par les 4 services, avec alias de payload compatibles entre les deux émetteurs historiques.
- **Journal d'audit** (`GET /api/v1/audit/evenements`) : réservé **ADMIN** (rôle exact issu du token, pas de sous-chaîne), filtres par action, type de cible, acteur et période, pagination.
- **Indicateurs publics F9** (`GET /api/v1/audit/indicateurs`) : agrégats `QUANTITES_RECUES`, `DONS_DISTRIBUES`, ventilation par catégorie ; recalcul **idempotent par reconstruction depuis le journal** (aucune donnée fictive), déclenché après chaque réception confirmée.
- Table `indicateur_agregat` conforme au référentiel §7.3.

### 3.8 Frontend Angular

- **Design system collectif** : classes partagées (`card`, `btn-*`, `badge-*`, `alert-*`, `data-table`, `form-field`), header/footer communs, toasts, boîte de confirmation, responsive (grilles 1→2 colonnes à 640 px).
- **Navigation par rôle** : le bandeau `perimetre-nav` n'affiche un lien que si le rôle de l'utilisateur y donne droit (`authService.hasAnyRole`) ; les routes sont en plus protégées par `roleGuard` + `data.roles`.
- **Intercepteur JWT** : `Authorization: Bearer` appliqué automatiquement sur tous les appels vers `environment.apiUrl` (la Gateway).
- Écrans : catalogue des besoins, connexion, inscription, profil, ma structure, mes besoins, administration (structures, utilisateurs), dons, décisions, console coordinateur, réceptions, journal d'audit, indicateurs, page introuvable.

---

## 4. Acteurs, fonctions et accès

### 4.1 Les quatre rôles

| Rôle | Qui c'est ? | Fonctions principales | Écrans / liens visibles |
|---|---|---|---|
| **DONATEUR** | Personne qui propose un don | Proposer des dons (ciblés ou non), suivre et annuler ses dons (motif obligatoire) | Mes dons |
| **REPRESENTANT** | Représentant d'une structure bénéficiaire (école, association) | Créer/rattacher sa structure, publier et gérer ses besoins, **décider** des affectations destinées à sa structure, **confirmer les réceptions** | Ma structure, Mes besoins, Décider, Réceptions |
| **COORDINATEUR** | Pilote des affectations de la plateforme | Rapprocher dons et besoins (créer les affectations), regrouper en opérations de distribution, suivre les jauges et l'avancement | Console coordinateur |
| **ADMIN** | Administrateur de la plateforme | Valider/refuser/suspendre les structures, gérer utilisateurs et rôles, consulter le journal d'audit, accès à tous les écrans | Tous les liens + Administration + Journal d'audit |

> Les visiteurs non connectés disposent du **catalogue public des besoins** et des pages de connexion/inscription.

### 4.2 Matrice des accès détaillée

| Fonctionnalité | ADMIN | REPRESENTANT | DONATEUR | COORDINATEUR | Contrôle réel |
|---|:---:|:---:|:---:|:---:|---|
| Consulter le catalogue des besoins publics + filtres | ✅ | ✅ | ✅ | ✅ | Public |
| Consulter le détail d'un besoin | ✅ | ✅ | ✅ | ✅ | Public |
| Créer / publier / modifier un besoin | ❌ | ✅ (structure validée) | ❌ | ❌ | 403 sinon |
| Proposer un don | ✅* | ✅* | ✅ | ✅* | Vérifié en direct |
| Consulter ses propres dons | ✅ | ✅* | ✅ | ✅* | `/dons/mes-dons` |
| Annuler un don (motif obligatoire — RM-07) | ✅ | ✅* | ✅ | ✅* | 400 sans motif |
| Créer une affectation (don + besoin — RM-01/06/11) | ✅* | ❌ | ❌ | ✅ | Vérifié en direct |
| Décider d'une affectation (accepter / partiel / refus motivé — RM-04) | ✅* | ✅ **pour sa structure seulement** | ❌ | ❌ (**403 ACCES_REFUSE**) | Vérifié en direct |
| Confirmer une réception (RM-08) | ✅* | ✅ **pour sa structure seulement** | ❌ | ❌ (**jamais le coordinateur**) | Vérifié en direct |
| Garde-fou réception > quantité acceptée | ✅ | ✅ | ❌ | ❌ | HTTP 409 |
| Piloter les opérations de distribution (RM-09) | ✅* | ❌ | ❌ | ✅ | COORDINATEUR |
| Consulter le journal d'audit (RM-12) | ✅ | ❌ | ❌ | ❌ | **403 sinon** |
| Consulter les indicateurs F9 | ✅ | ✅ | ✅ | ✅ | Utilisateurs connectés |
| Gérer les utilisateurs / rôles | ✅ | ❌ | ❌ | ❌ | ADMIN |
| Valider / refuser / suspendre les structures | ✅ | ❌ | ❌ | ❌ | Vérifié en direct |

\* Selon les règles du backend de Badr sur les endpoints correspondants.

### 4.3 Étanchéité et sécurité des accès

1. **La Gateway est le point d'entrée unique** : elle valide la signature et l'expiration du JWT, neutralise les en-têtes entrants, puis **injecte l'identité vérifiée** dans les en-têtes `X-User-Id`, `X-User-Roles`, `X-Structure-Id` transmis aux microservices.
2. **Les routes `/internal/**` sont bloquées** par la Gateway : la communication inter-services reste sur le réseau Docker interne.
3. **Chaque microservice re-vérifie les autorisations** (rôle exact, appartenance de structure, propriété de ressource) : le frontend n'est qu'un confort UX, jamais une barrière de sécurité.
4. **Isolation par structure** : un représentant ne peut décider ou réceptionner que pour **sa** structure (fermeture des failles IDOR vérifiée en Sprint 6).
5. **Rôle ADMIN exact** : la comparaison se fait sur l'égalité du rôle dans le token, pas sur une sous-chaîne.
6. **Erreurs normalisées** : toutes les erreurs suivent **ProblemDetail RFC 7807** (401, 403, 404, 409, 422, 400 couverts par tests).

---

## 5. Règles métier implémentées (RM)

| Règle | Description | Où |
|---|---|---|
| RM-01 | La structure destinataire d'une affectation doit être **validée** | `StructuresClient` (8083 → 8081) |
| RM-04 | La décision d'affectation appartient au **représentant destinataire** ; refus **motivé obligatoire** | `AffectationService` |
| RM-05 | Acceptation **partielle** possible (quantité réduite par le représentant) | `AffectationService` |
| RM-06 | **Concurrence** : verrou pessimiste don + table `verrou_besoin` → jamais de sur-réservation | `AffectationService`, `VerrouBesoin` |
| RM-07 | Annulation de don **motivée**, avec cascade | `DonService` |
| RM-08 | Réception réservée au **représentant de la structure destinataire**, plafonnée à la quantité acceptée, historique **append-only** | `ReceptionService` |
| RM-09 | Transitions d'opération strictes `PLANIFIEE → EN_COURS → CLOTUREE`, aucune réactivation | `OperationService` |
| RM-11 | Compatibilité **catégorie don ↔ besoin** sur le libellé officiel du référentiel | `AffectationService`, `BesoinsClient` |
| RM-12 | Journal d'audit réservé à l'**ADMIN**, rôle exact par token | `AuditQueryController` |

---

## 6. Sécurité — contrat JWT partagé

Clé symétrique HS256 définie par variables d'environnement (jamais versionnée) :

- `JWT_SECRET` : minimum 32 caractères ;
- `JWT_EXPIRATION_MS` : durée de validité (défaut `86400000` = 24 h).

| Claim | Type | Description |
|---|---|---|
| `sub` | UUID | Identifiant de l'utilisateur authentifié |
| `email` | string | Adresse e-mail |
| `roles` | string[] | Codes de rôles (`DONATEUR`, `REPRESENTANT`, `COORDINATEUR`, `ADMIN`) |
| `structureId` | UUID \| null | Structure rattachée (null si aucune) |
| `exp` | number | Expiration (epoch secondes) |

---

## 7. Démarrage

```bash
# 1. Variables d'environnement
cp .env.example .env        # renseigner DB_USER, DB_PASSWORD, JWT_SECRET (32 car. min)

# 2. Stack complète : 4 bases PostgreSQL 16 + 4 microservices + Gateway + frontend
docker compose up -d --build

# 3. Accès
#    Frontend  : http://localhost:4200
#    Gateway   : http://localhost:8080
#    Services  : 8081 / 8082 / 8083 / 8084
#    PostgreSQL: 5433–5436

# 4. Arrêt
docker compose down
```

En développement local : `./mvnw spring-boot:run` dans chaque service, `npm start` dans `frontend/`.

### Tests

| Suite | Commande |
|---|---|
| Tests d'un microservice (Testcontainers PostgreSQL réel) | `./mvnw -B test` (dans le dossier du service) |
| Tests frontend | `npx ng test --watch=false` |
| Parcours E2E de démonstration | `node e2e-parcours.mjs` (comptes `yassir.e2e.*@example.mr`) |

Derniers résultats : **Dons 63 tests + Audit 8 tests verts** (PostgreSQL réel), **Angular verts**, builds Maven et production Angular réussis.

### CI (GitHub Actions)

- `backend-build` : Java 21 (Temurin) → `mvnw test` sur les 5 modules (Gateway + 4 services) sur `push`/`pull_request` vers `main` et `develop`.
- `frontend-build` : Node 22 → `npm ci` + `npm run build`.

---

## 8. Parcours de démonstration (bout en bout)

1. **Inscription** d'un représentant → création de sa structure → **validation par l'ADMIN**.
2. Le représentant publie un besoin « 30 cahiers » (priorité haute).
3. Un donateur propose un don de 20 cahiers.
4. Le coordinateur **affecte 15 cahiers** au besoin (RM-01/06/11 vérifiées ; jauge de couverture 0 → 15 chez le service besoins).
5. Le représentant **accepte** l'affectation puis **confirme la réception** de 15 unités (RM-08 ; plafond : une réception de 20 aurait été rejetée en 409).
6. L'événement d'audit est visible dans `GET /api/v1/audit/evenements` (ADMIN) et l'indicateur `QUANTITES_RECUES = 15` apparaît sur `GET /api/v1/audit/indicateurs`.

---

## 9. Limites connues et chantiers futurs

- **Validation JWT côté services 8083/8084** : ces services font confiance aux en-têtes posés par la Gateway ; un accès direct hors Gateway accepterait une identité forgée (décision d'équipe en cours : répliquer le filtre JWT de Badr ou confiance réseau interne).
- **Ventilation F9 par structure/région** : non alimentée (les détails d'audit ne portent pas ces dimensions) ; seule la ventilation par catégorie est calculée.
- **Dons financiers** et **export CSV/PDF du journal d'audit** : chantiers fonctionnels restants, non entamés.
- **Sémantique `quantiteCouverte`** : implémentée = quantité *acceptée* ; alignement possible sur acceptée + reçue si l'équipe le décide.
