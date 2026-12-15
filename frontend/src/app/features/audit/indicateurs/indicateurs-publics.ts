import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AuditService, IndicateurResponse } from '../audit.service';
import { messageErreurApi } from '../../dons/don-list/don-list';
import { PerimetreNav } from '../../navigation/perimetre-nav';

/**
 * Vue publique des indicateurs (F9, référentiel §7.3) : statistiques
 * agrégées sans aucune donnée personnelle, lisibles sans authentification.
 */
@Component({
  selector: 'app-indicateurs-publics',
  imports: [CommonModule, PerimetreNav],
  templateUrl: './indicateurs-publics.html',
  styleUrl: './indicateurs-publics.scss',
})
export class IndicateursPublics implements OnInit {
  private readonly auditService = inject(AuditService);

  protected readonly indicateurs = signal<IndicateurResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.auditService.consulterIndicateurs().subscribe({
      next: (indicateurs) => {
        this.indicateurs.set(indicateurs);
        this.chargement.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargement.set(false);
      },
    });
  }

  /** Libellé lisible d'une clé publique. */
  libelle(cle: string): string {
    switch (cle) {
      case 'QUANTITES_RECUES':
        return 'Quantités reçues (unités)';
      case 'DONS_DISTRIBUES':
        return 'Dons distribués (équivalent unités)';
      default:
        return cle;
    }
  }
}
