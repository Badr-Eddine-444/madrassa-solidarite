import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuditService, IndicateurResponse } from '../audit.service';
import { messageErreurApi } from '../../dons/don-list/don-list';

/** Ligne de répartition par catégorie pour les barres horizontales (données réelles). */
interface BarreCategorie {
  categorie: string;
  valeur: number;
  largeurPct: number;
}

/**
 * Tableau de bord public des indicateurs (F9, référentiel §7.3) :
 * statistiques dépersonnalisées calculées depuis le journal d'audit
 * (service-audit-statistiques). Aucun chiffre n'est inventé : en l'absence
 * de données, un état vide propre est affiché.
 */
@Component({
  selector: 'app-indicateurs-publics',
  imports: [CommonModule, FormsModule],
  templateUrl: './indicateurs-publics.html',
  styleUrl: './indicateurs-publics.scss',
})
export class IndicateursPublics implements OnInit {
  private readonly auditService = inject(AuditService);

  protected readonly indicateurs = signal<IndicateurResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);

  /** Valeur du total général d'une clé (ventilation categorieCode === null). */
  protected readonly totalProposes = computed(() => this.totalPour('DONS_PROPOSES'));
  protected readonly totalRecus = computed(() => this.totalPour('QUANTITES_RECUES'));
  protected readonly totalDistribues = computed(() => this.totalPour('DONS_DISTRIBUES'));

  /** Répartition par catégorie des quantités reçues (barres proportionnelles). */
  protected readonly repartitionRecus = computed(() => this.barresPour('QUANTITES_RECUES'));
  /** Répartition par catégorie des dons proposés. */
  protected readonly repartitionProposes = computed(() => this.barresPour('DONS_PROPOSES'));

  /** Dernière date de mise à jour parmi les indicateurs retournés. */
  protected readonly derniereActualisation = computed(() => {
    const dates = this.indicateurs()
      .map((i) => i.dateModification)
      .filter(Boolean)
      .sort();
    return dates.length > 0 ? dates[dates.length - 1] : null;
  });

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.auditService.consulterIndicateurs().subscribe({
      next: (indicateurs) => {
        this.indicateurs.set(indicateurs);
        this.chargement.set(false);
      },
      error: (err) => {
        this.indicateurs.set([]);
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
      case 'DONS_PROPOSES':
        return 'Dons proposés (nombre)';
      default:
        return cle;
    }
  }

  private totalPour(cle: string): number {
    return (
      this.indicateurs().find((i) => i.cle === cle && !i.categorieCode)?.valeur ?? 0
    );
  }

  private barresPour(cle: string): BarreCategorie[] {
    const lignes = this.indicateurs()
      .filter((i) => i.cle === cle && i.categorieCode)
      .map((i) => ({ categorie: i.categorieCode as string, valeur: i.valeur }))
      .sort((a, b) => b.valeur - a.valeur);
    const max = lignes[0]?.valeur ?? 0;
    return lignes.map((l) => ({
      categorie: l.categorie,
      valeur: l.valeur,
      largeurPct: max > 0 ? Math.max(4, Math.round((l.valeur / max) * 100)) : 0,
    }));
  }
}
