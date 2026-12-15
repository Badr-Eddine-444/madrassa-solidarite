import { Routes } from '@angular/router';
import { DonList } from './features/dons/don-list/don-list';
import { AffectationDecisions } from './features/affectations/decisions/affectation-decisions';
import { CoordinateurConsole } from './features/affectations/coordinateur/coordinateur-console';
import { AffectationReceptions } from './features/affectations/receptions/affectation-receptions';
import { AuditJournal } from './features/audit/journal/audit-journal';
import { IndicateursPublics } from './features/audit/indicateurs/indicateurs-publics';
import { NotFound } from './shared/not-found/not-found';

/**
 * Routes du périmètre Yassir (Sprints 4–5), rendues accessibles au Sprint 6
 * (demande utilisateur du 2026-12-15). Préfixe collectif /api/v1 conservé
 * côté API ; les chemins d'URL ci-dessous sont les chemins frontend.
 *
 * Aucun guard n'est appliqué : roleGuard/Auth sont encore des stubs collectifs
 * (core/auth) qui ne lisent aucune identité — les attacher maintenant
 * n'apporterait aucune protection réelle. Les contrôles d'accès effectifs
 * restent côté backend (401 sans identité Gateway, 403 par rôle/objet).
 * Le branchement collectif (rôles JWT) reste à faire par l'équipe.
 *
 * Les composants des autres membres (besoins, structures, auth, dashboard)
 * ne sont volontairement pas routés ici : ils restent en squelettes
 * collectifs non livrés à router par leurs propriétaires.
 */
export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'dons' },
  { path: 'dons', component: DonList },
  { path: 'affectations/decider', component: AffectationDecisions },
  { path: 'affectations/coordinateur', component: CoordinateurConsole },
  { path: 'affectations/receptions', component: AffectationReceptions },
  { path: 'audit', component: AuditJournal },
  { path: 'indicateurs', component: IndicateursPublics },
  { path: '**', component: NotFound },
];
