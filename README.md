# MadrassaSolidarite
PFA 5IIR - EMSI Rabat.

## Demarrer
1. Copier le fichier d'environnement et renseigner une cle `JWT_SECRET` (32 caracteres minimum) :
   ```bash
   cp .env.example .env
   ```
2. Demarrer toute la stack (4 bases PostgreSQL 16, microservices, API Gateway et frontend Nginx) :
   ```bash
   docker compose up -d --build
   ```
3. Acceder aux services :
   - Frontend Angular : `http://localhost:4200`
   - API Gateway : `http://localhost:8080`
   - `service-utilisateurs-structures` : `http://localhost:8081`
   - `service-besoins` : `http://localhost:8082`
   - PostgreSQL : `5433` (`db_utilisateurs`), `5434` (`db_besoins`), `5435` (`db_dons`), `5436` (`db_audit`)
4. Arreter la stack :
   ```bash
   docker compose down
   ```

## Contrat JWT partage
Les microservices et la gateway s'appuient sur un jeton JWT signe avec une cle partagee definie via les variables d'environnement :

- `JWT_SECRET` : cle secrete symetrique (32 caracteres minimum, obligatoire, a definir dans `.env` et ne jamais versionner).
- `JWT_EXPIRATION_MS` : duree de validite du jeton en millisecondes (par defaut `86400000`, soit 24 h).

### Claims attendus
| Claim | Type | Description |
| --- | --- | --- |
| `sub` | `string` (UUID) | Identifiant UUID de l'utilisateur authentifie. |
| `email` | `string` | Adresse e-mail de l'utilisateur. |
| `roles` | `string[]` | Liste des codes de roles attribues a l'utilisateur. |
| `structureId` | `string` (UUID) \| `null` | Identifiant UUID de la structure rattachee (`null` si aucune). |
| `exp` | `number` | Timestamp d'expiration du jeton (epoch Unix en secondes). |
