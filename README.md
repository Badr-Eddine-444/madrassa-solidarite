# MadrassaSolidarite
PFA 5IIR - EMSI Rabat.

## Demarrer
1. cp .env.example .env
2. docker compose up -d
3. Lancer chaque service dans IntelliJ, puis cd frontend && ng serve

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
