# Matrice RBAC — Périmètre Yassir (Sprint 6)

> **Date** : 2026-12-16 · **Branche** : `feature/sprint6-yassir` · Les permissions ci-dessous sont vérifiées contre le **backend réel en cours** (tests E2E réels sur la Gateway :8080, parcours inscription → structure → besoin → don → affectation → décision → réception → audit → indicateurs). Ce qui est marqué « vérifié en direct » l'a été par appel API HTTP ; ce qui est marqué « déduit du code » s'appuie sur les contrôleurs/services/guards existants, non exécutés en direct.

## Rôles et étanchéité

| Rôle | Détenteur typique | Peut voir (liens du bandeau périmètre) |
|---|---|---|
| `DONATEUR` | Personne qui propose un don | Mes dons |
| `REPRESENTANT` | Représentant d'une structure bénéficiaire | Décider, Réceptions |
| `COORDINATEUR` | Pilote des affectations | Coordinateur |
| `ADMIN` | Administrateur plateforme | Tous les liens + journal d'audit |

Le bandeau de navigation (`features/navigation/perimetre-nav`) n'affiche un lien que si `authService.hasAnyRole(roles)` est vrai. Il ne confère aucune autorisation : les écrans restent protégés par `roleGuard` (collectif, inchangé) et par le backend (403/401 réels).

## Matrice des permissions

| Fonctionnalité | ADMIN | REPRESENTANT | DONATEUR | COORDINATEUR | Statut de vérification |
|---|---|---|---|---|---|
| Consulter les besoins publics (catalogue) | Oui | Oui | Oui | Oui | Déduit du code (Badr, public) |
| Filtrer besoins par catégorie / région / priorité | Oui | Oui | Oui | Oui | Déduit du code |
| Consulter le détail d'un besoin | Oui | Oui | Oui | Oui | Déduit du code |
| Créer un besoin | Non* | Oui, si structure validée | Non | Non | Déduit du code (`/api/v1/besoins`, REPRESENTANT) |
| Publier un besoin | Non* | Oui, si structure validée | Non | Non | Déduit du code (`POST .../publier`) |
| Modifier ses besoins | Non* | Oui, selon statut | Non | Non | Déduit du code |
| Proposer un don | Oui | Oui* | Oui | Oui* | **Vérifié en direct** (DONATEUR) |
| Consulter ses propres dons | Oui | Oui* | Oui | Oui* | **Vérifié en direct** (DONATEUR via `/api/v1/dons/mes-dons`) |
| Annuler un don (motif obligatoire) | Oui | Oui* | Oui | Oui* | Déduit du code (RM-07, annulation motivée) |
| Créer une affectation (don + besoin) | Oui* | Non | Non | Oui | **Vérifié en direct** (COORDINATEUR) |
| Décider (accepter / refuser / partiel) d'une affectation | Oui* | Oui — **pour sa structure seulement** | Non | Non (403) | **Vérifié en direct** (REPRESENTANT ; le COORDINATEUR reçoit un 403 `ACCES_REFUSE`) |
| Motif obligatoire en cas de refus | Oui | Oui | Non | Non | Déduit du code (RM-04) |
| Confirmer une réception (partielle ou complète) | Oui* | Oui — **pour sa structure seulement** | Non | Non (jamais) | **Vérifié en direct** (REPRESENTANT ; RM-08 : jamais le coordinateur) |
| Garde-fou : réception > quantité acceptée rejetée | Oui | Oui | Non | Non | **Vérifié en direct** (HTTP 409) |
| Consulter le journal d'audit | Oui | Non | Non | Non | **Vérifié en direct** (ADMIN ; 403 sinon) |
| Consulter les indicateurs F9 | Oui | Oui* | Oui* (public) | Oui* | **Vérifié en direct** (ADMIN ; route derrière JWT sur la Gateway) |
| Gestion des utilisateurs / rôles | Oui | Non | Non | Non | Déduit du code (`AdminController`, Badr) |
| Valider / refuser les structures | Oui | Non | Non | Non | **Vérifié en direct** (ADMIN via `/admin/structures/{id}/valider`) |

\* Selon règles du backend Badr ; non exécuté en direct pour ce rôle.

## Découvertes réalisées lors des tests E2E en direct

1. **La décision d'affectation appartient au REPRESENTANT**, pas au coordinateur. Un appel de décision par un COORDINATEUR renvoie `403 ACCES_REFUSE : "Rôle REPRESENTANT requis pour cette opération"`. La console coordinateur ne fait donc que *créer* et *superviser* les affectations.
2. **La réception est réservée au REPRESENTANT de la structure destinataire** (RM-08), jamais au coordinateur. Une réception qui ferait dépasser la quantité acceptée est rejetée (409).
3. **Un REPRESENTANT sans structure rattachée** ne peut ni créer de besoins (`403 Aucune structure rattachée au jeton JWT`), ni décider de réceptions. L'UI affiche un message explicite sur l'écran Décider (lien vers `/ma-structure`).
4. **L'inscription avec le rôle ADMIN est rejetée** (`403 : Impossible de s'auto-attribuer le rôle ADMIN à l'inscription`) — un administrateur ne peut se créer lui-même.
5. Le journal d'audit est sur `GET /api/v1/audit/evenements` (ADMIN, filtres action/cibleType/période) et les indicateurs sur `GET /api/v1/audit/indicateurs`.

## Ce qui n'est pas dans mon périmètre (interdit sans autorisation)

- `gateway/`, `service-utilisateurs-structures/`, `service-besoins/` (contrats, guards, intercepteurs JWT, header/footer collectifs, `docker-compose.yml`).
- La page de connexion et l'inscription (collectives, Badr).
- Le `roleGuard` collectif et l'intercepteur JWT.

## Recommandations d'interface (mon périmètre)

- Le bandeau `perimetre-nav` reflète déjà la matrice ci-dessus (rôles par lien).
- L'écran Décider affiche déjà un message clair quand un REPRESENTANT n'a pas de structure validée, avec lien vers Ma structure.
- Le tableau de bord Indicateurs (F9) affiche un état vide professionnel quand aucune donnée n'existe ; il est réservé aux utilisateurs authentifiés (la route publique sans JWT relève de Badr sur la Gateway).
