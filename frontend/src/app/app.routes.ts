import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';

// Écrans du périmètre Dons / Affectations / Audit
import { DonList } from './features/dons/don-list/don-list';
import { AffectationDecisions } from './features/affectations/decisions/affectation-decisions';
import { CoordinateurConsole } from './features/affectations/coordinateur/coordinateur-console';
import { AffectationReceptions } from './features/affectations/receptions/affectation-receptions';
import { AuditJournal } from './features/audit/journal/audit-journal';
import { IndicateursPublics } from './features/audit/indicateurs/indicateurs-publics';

export const routes: Routes = [
  // Accueil
  {
    path: '',
    redirectTo: 'besoins',
    pathMatch: 'full',
  },

  // Fonctionnalités collectives : Badr
  {
    path: 'besoins',
    loadComponent: () =>
      import('./features/besoins/besoin-list/besoin-list').then((m) => m.BesoinList),
    title: 'Besoins publiés — MadrassaSolidarité',
  },
  {
    path: 'connexion',
    loadComponent: () => import('./features/auth/login/login').then((m) => m.Login),
    title: 'Connexion — MadrassaSolidarité',
  },
  {
    path: 'inscription',
    loadComponent: () => import('./features/auth/register/register').then((m) => m.Register),
    title: 'Inscription — MadrassaSolidarité',
  },
  {
    path: 'profil',
    canActivate: [roleGuard],
    loadComponent: () => import('./features/profil/profil/profil').then((m) => m.Profil),
    title: 'Mon profil — MadrassaSolidarité',
  },
  {
    path: 'ma-structure',
    canActivate: [roleGuard],
    loadComponent: () =>
      import('./features/structures/ma-structure/ma-structure').then((m) => m.MaStructure),
    title: 'Ma structure — MadrassaSolidarité',
  },
  {
    path: 'mes-besoins',
    canActivate: [roleGuard],
    data: { roles: ['REPRESENTANT', 'ADMIN'] },
    loadComponent: () =>
      import('./features/besoins/mes-besoins/mes-besoins').then((m) => m.MesBesoins),
    title: 'Mes besoins — MadrassaSolidarité',
  },
  {
    path: 'admin/structures',
    canActivate: [roleGuard],
    data: { roles: ['ADMIN'] },
    loadComponent: () => import('./features/admin/structures/structures').then((m) => m.Structures),
    title: 'Administration des structures — MadrassaSolidarité',
  },
  {
    path: 'admin/utilisateurs',
    canActivate: [roleGuard],
    data: { roles: ['ADMIN'] },
    loadComponent: () =>
      import('./features/admin/utilisateurs/utilisateurs').then((m) => m.AdminUtilisateurs),
    title: 'Administration des utilisateurs — MadrassaSolidarité',
  },

  // Fonctionnalités métier : Yassir — data.roles alignée sur les rôles
  // backend (Décisions/Réceptions : REPRESENTANT ; Coordinateur :
  // COORDINATEUR ; Audit : ADMIN — le backend reste la source de vérité,
  // le guard est un confort UX).
  {
    path: 'dons',
    canActivate: [roleGuard],
    data: { roles: ['DONATEUR', 'ADMIN'] },
    component: DonList,
    title: 'Gestion des dons — MadrassaSolidarité',
  },
  {
    path: 'affectations/decider',
    canActivate: [roleGuard],
    data: { roles: ['REPRESENTANT', 'ADMIN'] },
    component: AffectationDecisions,
    title: 'Décisions des affectations — MadrassaSolidarité',
  },
  {
    path: 'affectations/coordinateur',
    canActivate: [roleGuard],
    data: { roles: ['COORDINATEUR', 'ADMIN'] },
    component: CoordinateurConsole,
    title: 'Console coordinateur — MadrassaSolidarité',
  },
  {
    path: 'affectations/receptions',
    canActivate: [roleGuard],
    data: { roles: ['REPRESENTANT', 'ADMIN'] },
    component: AffectationReceptions,
    title: 'Réceptions — MadrassaSolidarité',
  },
  {
    path: 'audit',
    canActivate: [roleGuard],
    data: { roles: ['ADMIN'] },
    component: AuditJournal,
    title: 'Journal d’audit — MadrassaSolidarité',
  },
  {
    path: 'indicateurs',
    canActivate: [roleGuard],
    component: IndicateursPublics,
    title: 'Indicateurs — MadrassaSolidarité',
  },

  // Page introuvable
  {
    path: '**',
    loadComponent: () => import('./shared/not-found/not-found').then((m) => m.NotFound),
    title: 'Page introuvable — MadrassaSolidarité',
  },
];
