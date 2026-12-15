import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

/**
 * Bandeau de navigation du périmètre Yassir (Sprint 6) : permet de naviguer
 * entre les écrans dons/affectations/réceptions/audit/indicateurs sans saisir
 * les URL. Solution minimale et isolée — le layout collectif (core/layout)
 * n'existe qu'en squelettes vides et n'est pas modifié.
 */
@Component({
  selector: 'app-perimetre-nav',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './perimetre-nav.html',
  styleUrl: './perimetre-nav.scss',
})
export class PerimetreNav {}
