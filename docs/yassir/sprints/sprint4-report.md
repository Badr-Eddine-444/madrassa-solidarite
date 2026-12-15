# Rapport Sprint 4 — Concurrence renforcée + écrans Angular dons/décisions

**Branche :** `feature/sprint4-yassir` (depuis Sprint 3, commité par Yassir, 8898469). **Rien n'est commité ni poussé** — en attente de validation.

## Objectifs (planning du guide personnel)
1. Sérialisation par besoin : deux affectations simultanées sur des dons différents visant le même besoin ne doivent jamais dépasser le résiduel (RM-06, référentiel §6.5).
2. Test de double affectation simultanée sur PostgreSQL réel : une seule réussit, l'autre reçoit 409.
3. Écrans Angular donateur (proposer / mes dons / annulation) et représentant (à-decider, accepter / partiel / refuser).

## 1. Verrou par besoin (backend)

**Nouvelle migration `V7__verrou_besoin.sql`** — table de contrôle sans donnée métier :

```sql
CREATE TABLE verrou_besoin (
    besoin_id UUID PRIMARY KEY,
    date_creation TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

- Pas de clé étrangère vers le besoin : la quantité demandée vit dans la base du service-besoins de Badr ; la ligne de contrôle ne sert qu'à verrouiller, dans notre base, par `besoin_id`.
- **`VerrouBesoinRepository`** :
  - `insertIfAbsent(besoinId)` — `INSERT … ON CONFLICT (besoin_id) DO NOTHING` : création atomique et sans conflit si deux transactions insèrent la même ligne simultanément (la seconde attend la fin de la première puis ne fait rien).
  - `findByBesoinIdForUpdate(besoinId)` — `@Lock(LockModeType.PESSIMISTIC_WRITE)` (jakarta.persistence) : `SELECT … FOR UPDATE`.

**`AffectationService.creer`** — dans la transaction, ordre d'acquisition constant :

1. Verrou pessimiste sur le **don** (`DonRepository.findByIdForUpdate`) — mécanisme Sprint 3 inchangé ;
2. Contrôles don/besoin/catégorie/unité et solde du don (erreurs rapides avant verrou global) ;
3. `insertIfAbsent(besoinId)` puis `findByBesoinIdForUpdate(besoinId)` — **verrou par besoin** ;
4. Lecture de `sumQuantiteReserveeByBesoin` (décisions ≠ REFUSEE, statut ≠ ANNULEE) et contrôle du résiduel ;
5. Écriture de l'affectation + recalcul des compteurs + audit.

L'ordre don → besoin est respecté par tous les chemins d'écriture : le détenteur du verrou besoin n'attend jamais un don détenu par un autre créateur d'affectation, donc **aucun deadlock possible**. Si le créateur détenteur du verrou besoin échoue (solde insuffisant…), la transaction est annulée et le verrou libéré.

**Pourquoi une table de contrôle :** le `SELECT … FOR UPDATE` exige une ligne locale à verrouiller ; il n'existe aucune ligne `besoin` dans notre base (elle appartient à Badr). La ligne est créée à la demande, de façon idempotente, sans toucher au schéma ni au code de Badr.

## 2. Test de concurrence réel (PostgreSQL + Testcontainers)

`AffectationApiIntegrationTest.affectationsConcurrentesMemeBesoin_uneSeuleReussit` :

- Besoin fictif de 30 (faux service-besoins local), **deux dons différents** de 20 chacun ;
- Deux requêtes HTTP concurrentes (`POST /api/v1/affectations`, quantités 15 et 16 = 31 > 30), démarrées ensemble par `CountDownLatch` sur un pool de 2 threads ;
- Assertions : exactement **1× HTTP 201** et **1× HTTP 409 `QUANTITE_DEPASSE`** ; toute autre réponse (5xx, erreur réseau) fait échouer le test (`erreurs` collectées) ; somme en base ≤ 30 ;
- Exécuteur local fermé en `finally` (`shutdownNow`), `done.await` borné à 30 s.

Vérifié sur PostgreSQL 16 réel (Testcontainers) : sans le verrou par besoin, les deux transactions liraient le même résiduel (30) avant écriture et les deux créations passeraient (31 au total) — avec le verrou, la seconde voit le résiduel recalculé après commit de la première et reçoit 409.

## 3. Écrans Angular (périmètre dons/affectations uniquement)

Nouveaux fichiers, sans modification des mécanismes partagés (auth/guard/intercepteur/routes restent en stub collectif) :

- `features/dons/dons.service.ts` — `DonsService` : `proposerDon` (POST /api/v1/dons), `mesDons` (GET /mes-dons, filtre statut + pagination), `annulerDon` (POST /{id}/annulation, motif obligatoire). Modèles alignés sur `DonResponse`/`PageResponse`.
- `features/dons/don-list/` — écran donateur complété : formulaire de proposition (catégorie, quantité, unité, besoin cible facultatif, état descriptif), tableau de suivi (quantités proposée/affectée/acceptée/reçue, solde, statut), annulation avec motif obligatoire (§7.2).
- `features/affectations/affectations.service.ts` — `AffectationsService` : `aDecider` (GET /api/v1/affectations/a-decider), `decider` (POST /{id}/decision, RM-04).
- `features/affectations/decisions/` — écran représentant : liste des affectations en attente pour sa structure, acceptation totale, acceptation partielle (quantité bornée 1..affectée−1 côté client, re-validée côté serveur), refus avec motif obligatoire.

Les erreurs affichées proviennent du `ProblemDetail` Spring (champ `detail`), format commun RM-12. Aucun garde ni intercepteur n'est modifié ; le branchement (`provideHttpClient(withInterceptors([jwtInterceptor]))` dans `app.config.ts`, routes vers `DonList` et `AffectationDecisions` dans `app.routes.ts` avec `roleGuard`) reste à faire par l'équipe frontend dans les fichiers partagés.

## 4. Tests exécutés

| Suite | Résultat |
|---|---|
| `AffectationServiceTest` (20 unitaires, mocks alignés sur le verrou) | OK |
| `AffectationApiIntegrationTest` (4, Testcontainers PostgreSQL 16, dont concurrence 15 vs 16) | OK |
| Suite complète Dons `mvnw clean test` | **58/58 OK** |
| Suite complète Audit `mvnw clean test` | **5/5 OK** |
| Angular `ng build` | OK |
| Angular `ng test --watch=false` | **20/20 OK** (7 nouveaux : 2 composants + 3 DonsService + 2 AffectationsService) |

## 5. Limitations connues

1. **Branchement frontend collectif à faire** : routes, `provideHttpClient` et intercepteur JWT sont des fichiers partagés en stub (routes vides, `jwtInterceptor` no-op) — hors de mon périmètre ; mes écrans sont prêts à être routés.
2. **JWT de Badr non livré** : le backend attend toujours les en-têtes Gateway ; côté UI, l'auth réelle viendra avec l'intercepteur collectif.
3. La ligne `verrou_besoin` n'est jamais purgée (une par besoin utilisé) : volumétrie négligeable, nettoyage éventuel au Sprint 6 si besoin.
4. Le test de concurrence utilise 2 threads ; un stress plus large (jeu ~1000 dons, plus de threads) est prévu au Sprint 6.

## 6. Conclusion

Sprint 4 **implémenté et vérifié** : sérialisation par besoin prouvée sur PostgreSQL réel (1×201 / 1×409, aucune dérive du résiduel), écrans dons et décisions livrés avec tests. **En attente de validation Yassir avant commit.** Aucun commit, aucun push, aucun fichier hors périmètre modifié.
