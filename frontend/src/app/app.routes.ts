import { Routes } from '@angular/router';
import { roleGuard } from './core/auth/role.guard';

export const routes: Routes = [
  {
    path: '',
    redirectTo: 'besoins',
    pathMatch: 'full',
  },
  {
    path: 'besoins',
    loadComponent: () =>
      import('./features/besoins/besoin-list/besoin-list').then((m) => m.BesoinList),
    title: 'Besoins publiés — MadrassaSolidarité',
  },
  {
    path: 'connexion',
    loadComponent: () =>
      import('./features/auth/login/login').then((m) => m.Login),
    title: 'Connexion — MadrassaSolidarité',
  },
  {
    path: 'inscription',
    loadComponent: () =>
      import('./features/auth/register/register').then((m) => m.Register),
    title: 'Inscription — MadrassaSolidarité',
  },
  {
    path: 'profil',
    canActivate: [roleGuard],
    loadComponent: () =>
      import('./features/profil/profil/profil').then((m) => m.Profil),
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
    loadComponent: () =>
      import('./features/admin/structures/structures').then((m) => m.Structures),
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
  {
    path: '**',
    loadComponent: () =>
      import('./shared/not-found/not-found').then((m) => m.NotFound),
    title: 'Page introuvable — MadrassaSolidarité',
  },
];
