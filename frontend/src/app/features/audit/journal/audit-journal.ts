import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuditService, EvenementAuditResponse } from '../audit.service';
import { messageErreurApi } from '../../dons/don-list/don-list';

/**
 * Journal d'audit admin (Sprint 5, RM-12) : lecture réservée ADMIN côté
 * backend (403 sinon). Filtres action/cibleType/période, append-only.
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
}
