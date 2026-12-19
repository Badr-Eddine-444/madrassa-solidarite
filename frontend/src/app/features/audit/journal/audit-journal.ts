import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuditService, EvenementAuditResponse } from '../audit.service';
import { messageErreurApi } from '../../dons/don-list/don-list';

export interface DetailChip {
  cle: string;
  valeur: string;
  valeurAffichee: string;
  estRaccourcie: boolean;
}

const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Journal d'audit admin : lecture réservée ADMIN côté backend (403 sinon).
 * Filtres action/cibleType/période.
 */
@Component({
  selector: 'app-audit-journal',
  imports: [CommonModule, FormsModule],
  templateUrl: './audit-journal.html',
  styleUrl: './audit-journal.scss',
})
export class AuditJournal implements OnInit {
  private readonly auditService = inject(AuditService);

  protected readonly evenements = signal<EvenementAuditResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly totalElements = signal(0);

  protected filtreAction = '';
  protected filtreCibleType = '';
  protected filtreDebut = '';
  protected filtreFin = '';
  protected page = 0;
  protected readonly taille = 20;

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.auditService
      .consulterJournal(
        {
          action: this.filtreAction.trim() || undefined,
          cibleType: this.filtreCibleType.trim() || undefined,
          // Le backend attend un Instant ISO : la date seule est complétée côté client.
          debut: this.filtreDebut ? `${this.filtreDebut}T00:00:00Z` : undefined,
          fin: this.filtreFin ? `${this.filtreFin}T23:59:59Z` : undefined,
        },
        this.page,
        this.taille,
      )
      .subscribe({
        next: (resultat) => {
          this.evenements.set(resultat.contenu);
          this.totalElements.set(resultat.totalElements);
          this.chargement.set(false);
        },
        error: (err) => {
          this.erreur.set(messageErreurApi(err));
          this.chargement.set(false);
        },
      });
  }

  filtrer(): void {
    this.page = 0;
    this.charger();
  }

  reinitialiserFiltres(): void {
    this.filtreAction = '';
    this.filtreCibleType = '';
    this.filtreDebut = '';
    this.filtreFin = '';
    this.page = 0;
    this.charger();
  }

  pagePrecedente(): void {
    if (this.page > 0) {
      this.page--;
      this.charger();
    }
  }

  pageSuivante(): void {
    if ((this.page + 1) * this.taille < this.totalElements()) {
      this.page++;
      this.charger();
    }
  }

  protected serviceCourt(source: string): string {
    return source.replace(/^service-/i, '');
  }

  protected idCourt(id: string): string {
    return id.length > 8 ? `${id.substring(0, 8)}…` : id;
  }

  protected actionBadgeClasse(action: string): string {
    const upper = action.toUpperCase();
    if (/(ACCEPTE|ACCEPTEE|CONFIRME|CONFIRMEE|VALIDEE|VALIDER|DISTRIBUE|DISTRIBUEE)/.test(upper)) {
      return 'badge-success';
    }
    if (/(ANNULE|ANNULEE|REFUSE|REFUSEE|SUSPEND|REJET)/.test(upper)) {
      return 'badge-danger';
    }
    if (/(CREE|CREEE|PROPOSE|PROPOSEE|PUBLIE|PUBLIEE|AFFECTE|AFFECTEE|INSCRIP)/.test(upper)) {
      return 'badge-info';
    }
    return 'badge-neutral';
  }

  protected parserDetails(details: string | null): DetailChip[] | null {
    if (!details || !details.trim()) {
      return null;
    }
    const segments = details
      .split(',')
      .map((segment) => segment.trim())
      .filter(Boolean);
    if (segments.length === 0) {
      return null;
    }
    const paires: DetailChip[] = [];
    for (const segment of segments) {
      const indexEgal = segment.indexOf('=');
      if (indexEgal <= 0) {
        return null;
      }
      const cle = segment.slice(0, indexEgal).trim();
      const valeur = segment.slice(indexEgal + 1).trim();
      if (!cle || /\s/.test(cle)) {
        return null;
      }
      const estUuid = UUID_REGEX.test(valeur);
      paires.push({
        cle,
        valeur,
        valeurAffichee: estUuid ? `${valeur.substring(0, 8)}…` : valeur,
        estRaccourcie: estUuid,
      });
    }
    return paires;
  }
}
