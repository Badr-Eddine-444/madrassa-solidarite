import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { RoleCode } from '../../core/models/auth.models';

/**
 * Navigation du périmètre Yassir (Sprint 6, harmonisée 2026-12-15).
 *
 * Le Header collectif de Badr ne contient que ses propres liens ; ce
 * bandeau isolé ne le concurrence pas et ne le modifie pas. Il affiche,
 * selon les rôles réellement définis par l'équipe (authService.userRoles),
 * le sous-ensemble autorisé des 6 modules :
 *
 * - Dons               : DONATEUR, COORDINATEUR, ADMIN
 * - Décider            : REPRESENTANT, ADMIN
 * - Coordinateur       : COORDINATEUR, ADMIN
 * - Réceptions         : REPRESENTANT, ADMIN
 * - Journal d'audit    : ADMIN
 * - Indicateurs (F9)   : tout utilisateur authentifié
 *
 * Le bandeau entier est masqué tant que l'utilisateur n'est pas connecté :
 * aucune entrée « Dons & distribution » ni « Indicateurs » n'apparaît sur les
 * pages publiques.
 *
 * Les pages non autorisées restent protégées par roleGuard + le backend ;
 * ce bandeau ne fait que refléter les autorisations, il n'en accorde aucune.
 * Un REPRESENTANT sans structure voit quand même les liens Décider/
 * Réceptions : ces écrans affichent alors un message explicatif (voir
 * affectation-decisions.ts / affectation-receptions.ts) — le rattachement
 * à une structure relève de la gestion de compte (Badr, page Ma structure).
 */
@Component({
  selector: 'app-perimetre-nav',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './perimetre-nav.html',
  styleUrl: './perimetre-nav.scss',
})
export class PerimetreNav {
  protected readonly authService = inject(AuthService);

  /** Liens du périmètre, ordonnés selon le flux métier réel :
   *  don proposé → rapprochement (coordinateur) → décision (représentant)
   *  → réception → traçabilité (audit) → indicateurs publics. */
  protected readonly liens: Array<{ chemin: string; libelle: string; roles: RoleCode[] | null }> = [
    { chemin: '/dons', libelle: 'Mes dons', roles: ['DONATEUR', 'ADMIN'] },
    { chemin: '/affectations/coordinateur', libelle: 'Coordinateur', roles: ['COORDINATEUR', 'ADMIN'] },
    { chemin: '/affectations/decider', libelle: 'Décider', roles: ['REPRESENTANT', 'ADMIN'] },
    { chemin: '/affectations/receptions', libelle: 'Réceptions', roles: ['REPRESENTANT', 'ADMIN'] },
    { chemin: '/audit', libelle: "Journal d'audit", roles: ['ADMIN'] },
    { chemin: '/indicateurs', libelle: 'Indicateurs', roles: null },
  ];

  /** Un lien est visible si roles == null (tous authentifiés) ou si l'utilisateur a un des rôles. */
  estVisible(roles: RoleCode[] | null): boolean {
    return roles === null || this.authService.hasAnyRole(roles);
  }
}
