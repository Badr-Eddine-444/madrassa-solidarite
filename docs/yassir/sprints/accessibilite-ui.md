# Accessibilité UI — Rendre les écrans Angular du périmètre navigables (post-Sprint 6)

**Demande utilisateur (2026-12-15)** : rendre accessibles et fonctionnelles les interfaces Angular du
périmètre Yassir dans le navigateur (`npm start` → `http://localhost:4200` affichait le placeholder
généré `Hello, frontend`, `app.routes.ts` vide).

**Choix validés par l'utilisateur avant modification** : Option A (compléter `app.routes.ts` vide +
`provideHttpClient()` sans intercepteur + navigation minimale isolée) et accès API **via la Gateway**
(URLs relatives `/api/v1/...` inchangées).

**Aucun commit, aucun push.** Branche courante : `feature/sprint6-yassir`.

## 1. Routes configurées (frontend/src/app/app.routes.ts)

| URL locale | Composant | Écran |
|---|---|---|
| `/` | redirection vers `/dons` | — |
| `/dons` | `DonList` | Mes dons : proposer un don (RM-03), suivi des quantités/solde (RM-06), annulation avec motif (§7.2) |
| `/affectations/decider` | `AffectationDecisions` | Décisions du représentant : accepter / partiellement accepter / refuser avec motif (RM-04) |
| `/affectations/coordinateur` | `CoordinateurConsole` | Offres non ciblées, création d'affectation (RM-05/06/11), affectations disponibles, opérations (RM-07/09) |
| `/affectations/receptions` | `AffectationReceptions` | Réceptions (RM-08) : quantité, date, conformité + commentaire d'écart obligatoire, historique append-only |
| `/audit` | `AuditJournal` | Journal d'audit admin (RM-12) : filtres action/cible/période, pagination |
| `/indicateurs` | `IndicateursPublics` | Indicateurs publics F9 (sans authentification) |
| `/**` | `NotFound` (existant) | Page 404 |

Aucun composant fictif créé ; les écrans routés sont exactement ceux des Sprints 4–5
(`features/dons/don-list`, `features/affectations/decisions|coordinateur|receptions`,
`features/audit/journal|indicateurs`), tous standalone (`imports: [...]`, pas de NgModule).

**Non routés volontairement** (squelettes collectifs non livrés, hors périmètre) : `besoin-list`,
`structures`, `login`, `register`, `dashboard`, et le layout `core/layout` (header/footer vides).
Aucune route collective n'a été écrasée : `app.routes.ts` était **vide** avant cette modification.

## 2. Navigation

Nouveau composant isolé **`features/navigation/perimetre-nav`** (`<app-perimetre-nav />`) :
bandeau avec liens `routerLink` vers les 6 URLs ci-dessus, injecté en tête des 6 templates
du périmètre. Le layout collectif de Badr (`core/layout`) n'existe qu'en stubs vides et n'est
**pas** modifié ni remplacé.

## 3. Fichiers modifiés

| Fichier | Modification |
|---|---|
| `frontend/src/app/app.routes.ts` | Routes du périmètre (vide → 6 routes + redirection + 404) |
| `frontend/src/app/app.config.ts` | `provideHttpClient()` ajouté (**sans** intercepteur : `jwtInterceptor` collectif reste un stub non branché) — sans lui, tout écran appelant l'API plantait (`NullInjectorError: HttpClient`) |
| `frontend/src/app/app.html` | Placeholder généré par `ng new` retiré → `<router-outlet />` seul |
| `frontend/src/app/app.spec.ts` | Test du titre supprimé (placeholder retiré), `provideRouter(routes)` ajouté, assertion sur le router-outlet |
| `frontend/src/app/features/dons/don-list.{ts,spec.ts}` (+ `.html`) | Import `PerimetreNav`, bandeau en tête, `provideRouter` dans le spec |
| `frontend/src/app/features/affectations/decisions/*` | Idem |
| `frontend/src/app/features/affectations/coordinateur/*` | Idem |
| `frontend/src/app/features/affectations/receptions/*` | Idem |
| `frontend/src/app/features/audit/journal/*` | Idem |
| `frontend/src/app/features/audit/indicateurs/*` | Idem |

## 4. Fichiers créés

- `frontend/src/app/features/navigation/perimetre-nav.ts`
- `frontend/src/app/features/navigation/perimetre-nav.html`
- `frontend/src/app/features/navigation/perimetre-nav.scss`
- `frontend/src/app/features/navigation/perimetre-nav.spec.ts` (création + présence des 6 liens)
- `docs/yassir/sprints/accessibilite-ui.md` (ce rapport), `docs/yassir/PROGRESS.md` (mise à jour)

## 5. Tests effectués

| Vérification | Résultat |
|---|---|
| `npx ng build` (depuis `frontend/`) | **OK** (bundle 320 kB, aucun warning bloquant) |
| `npx ng test --watch=false` | **33/33 verts** (24 fichiers ; +2 : navigation créée/liens, shell router-outlet ; specs alignés avec `provideRouter`) |
| Imports/routes | Build + tests valident que chaque route charge le bon composant standalone |
| Régressions | Aucune page routée n'a régressé ; les stubs collectifs (header/footer/dashboard/login/besoins/structures) restent compilés mais non routés |

## 6. Authentification et dépendances API (à connaître pour tester)

- **Aucun guard appliqué** : `roleGuard`/`Auth` sont des stubs collectifs qui ne lisent aucune
  identité (`return true`). Les attacher n'apporterait aucune protection réelle ; les contrôles
  d'accès effectifs restent côté backend (401 sans en-tête d'identité Gateway, 403 par rôle/objet).
- **Aucun intercepteur attaché** : `jwtInterceptor` est un stub collectif no-op ; il n'a **pas** été
  modifié. Quand Badr livrera le JWT, l'équipe l'attachera dans `app.config.ts`
  (`provideHttpClient(withInterceptors([jwtInterceptor]))`).
- **Accès API via la Gateway (8080)** : les services gardent leurs URLs relatives `/api/v1/...`.
  Pour que les pages fonctionnent réellement, il faut que :
  1. la **Gateway déclare les routes** vers `service-dons-distribution` (:8083) et
     `service-audit-statistiques` (:8084) — son `application.yml` ne contient **aucune route**
     aujourd'hui (fichier de Badr, non modifié) ;
  2. les en-têtes d'identité Gateway (`X-Utilisateur-Id`, `X-Utilisateur-Roles`, `X-Structure-Id`)
     soient posés par la Gateway après validation JWT.
- Sans Gateway routée, les pages **s'affichent et naviguent**, mais les appels API échouent
  proprement (messages d'erreur `detail` affichés dans les écrans) — aucune donnée fictive n'est
  utilisée pour simuler un fonctionnement.
- **Vues publiques** : `/indicateurs` fonctionne sans authentification dès que la Gateway route
  `GET /api/v1/indicateurs` vers le service audit.

## 7. Confirmation de périmètre

- **Non modifiés** : `gateway/`, `service-utilisateurs-structures/`, `service-besoins/`,
  `frontend/src/app/core/auth/*` (Auth, jwtInterceptor, roleGuard), `core/layout/*`,
  les écrans des autres membres (besoins, structures, auth, dashboard), contrats API collectifs.
- `app.routes.ts` et `app.config.ts` : fichiers collectifs **vides/incomplets** complétés de façon
  additive uniquement (aucune route existante écrasée — il n'y en avait aucune ; aucun provider
  existant retiré). À arbitrer avec l'équipe au prochain branchement collectif.
- Aucun commit, aucun push, aucune fusion. Branche laissée à `feature/sprint6-yassir` pour gestion
  Git par Yassir.

## 8. Commandes exactes pour lancer

```powershell
# Frontend (depuis la racine du repo)
cd frontend
npm start
# => http://localhost:4200  (redirige vers /dons)

# Pour des données réelles, démarrer en plus (dans d'autres terminaux) :
# - PostgreSQL db_dons (:5435) et db_audit (:5436) — docker compose du projet
# - service-dons-distribution (:8083) :  ./service-dons-distribution/mvnw -f service-dons-distribution/pom.xml spring-boot:run
# - service-audit-statistiques (:8084) : ./service-audit-statistiques/mvnw -f service-audit-statistiques/pom.xml spring-boot:run
# - la Gateway (:8080) avec les routes /api/v1/** déclarées vers les deux services (à faire par Badr)
```

Vérifications : `cd frontend && npx ng build && npx ng test --watch=false`.

## 9. Incident « Erreur HTTP 200 » — diagnostic et correction (2026-12-15, après accessibilité)

**Symptôme** : toutes les pages affichaient « Erreur HTTP 200 » alors que le statut HTTP était 200.

**Cause exacte (prouvée par sondes curl sur le dev-server de l'utilisateur)** : aucun proxy Angular
n'était configuré (`proxy.conf.json` absent, `proxyConfig` absent de `angular.json`) et la Gateway
(:8080) ne déclare **aucune route**. Les appels relatifs `/api/v1/...` tombaient donc sur le
**fallback SPA** du dev-server (:4200), qui sert `index.html` (HTTP 200, `text/html`) pour les requêtes
de navigation — ou un 404 HTML pour les requêtes `Accept: application/json`. HttpClient tente de parser
ce HTML en JSON → `HttpErrorResponse` (status 200, `error` = chaîne HTML) → `messageErreurApi`
retombait sur `Erreur HTTP ${status}`. Les DTO TypeScript, le JSON backend et les services backend
sont **corrects** (prouvés par les suites MockMvc/Testcontainers) ; le bug était l'absence de chaîne
API joignable depuis le navigateur.

**Correction appliquée (options 1+3 validées par l'utilisateur)** :

| Fichier | Modification |
|---|---|
| `frontend/proxy.conf.json` (créé) | `/api` → `http://localhost:8080` (Gateway), `changeOrigin` |
| `frontend/angular.json` | `"proxyConfig": "proxy.conf.json"` dans les options `serve` |
| `frontend/src/app/features/dons/don-list/don-list.ts` | `messageErreurApi` : une réponse 2xx non-JSON affiche désormais « Réponse non JSON (HTTP …) — réponse reçue : « … » (vérifiez le proxy /api vers la Gateway :8080 et ses routes) » au lieu de « Erreur HTTP 200 » |
| `frontend/src/app/features/dons/don-list/don-list.spec.ts` | +2 tests : 200 non-JSON explicite ; vraie erreur 409 conserve le `detail` ProblemDetail |

**Vérification** : second dev-server (port 4210, sans toucher à la session :4200 de l'utilisateur) —
`/api/v1/indicateurs` renvoie désormais **HTTP 500 du proxy** (« Error occurred while trying to proxy… »
car la Gateway n'est pas démarrée), et non plus le HTML SPA. La navigation SPA reste intacte.

**Dépendance collective bloquante restante (hors périmètre)** : la Gateway (:8080) ne déclare aucune
route (`gateway/.../application.yml` sans `spring.cloud.gateway.routes`) et elle n'était pas démarrée
pendant le diagnostic ; les services :8083/:8084 n'étaient pas démarrés non plus. Pour des données
réelles : Badr déclare les routes `/api/v1/dons/**`, `/api/v1/affectations/**`, `/api/v1/operations/**`
→ :8083 et `/api/v1/evenements/**`, `/api/v1/indicateurs/**` → :8084, pose les en-têtes d'identité,
puis les 6 pages fonctionneront sans autre changement frontend. Aucun fichier de Badr n'a été modifié.
