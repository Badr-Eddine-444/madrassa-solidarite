import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AffectationResponse, AffectationsService } from '../affectations.service';
import { CoordinateurService, OperationResponse } from '../coordinateur.service';
import { DonResponse } from '../../dons/dons.service';
import { messageErreurApi } from '../../dons/don-list/don-list';
import { PerimetreNav } from '../../navigation/perimetre-nav';

/**
 * Écran coordinateur (Sprint 5) : offres non ciblées disponibles (RM-03),
 * création d'affectations don → besoin (RM-05, RM-06, RM-11), regroupement
 * des affectations acceptées dans des opérations (RM-07) et transitions (RM-09).
 */
@Component({
  selector: 'app-coordinateur-console',
  imports: [CommonModule, FormsModule, PerimetreNav],
  templateUrl: './coordinateur-console.html',
  styleUrl: './coordinateur-console.scss',
})
export class CoordinateurConsole implements OnInit {
  private readonly coordinateurService = inject(CoordinateurService);
  private readonly affectationsService = inject(AffectationsService);

  // Dons non ciblés
  protected readonly dons = signal<DonResponse[]>([]);
  protected readonly chargementDons = signal(false);

  // Création d'affectation
  protected donSelectionne: DonResponse | null = null;
  protected besoinId = '';
  protected quantite = 1;

  // Affectations acceptées disponibles (non regroupées)
  protected readonly disponibles = signal<AffectationResponse[]>([]);
  protected readonly selection = new Set<string>();

  // Opérations
  protected readonly operations = signal<OperationResponse[]>([]);
  protected readonly chargementOperations = signal(false);
  protected datePrevue = '';
  protected notesOperation = '';
  protected operationDetail: OperationResponse | null = null;

  protected readonly erreur = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);

  ngOnInit(): void {
    this.chargerDons();
    this.chargerOperations();
    this.chargerDisponibles();
  }

  chargerDons(): void {
    this.chargementDons.set(true);
    this.coordinateurService.donsNonCibles().subscribe({
      next: (page) => {
        this.dons.set(page.contenu);
        this.chargementDons.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargementDons.set(false);
      },
    });
  }

  chargerDisponibles(): void {
    this.affectationsService.disponibles().subscribe({
      next: (page) => this.disponibles.set(page.contenu),
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }

  selectionnerDon(don: DonResponse): void {
    this.donSelectionne = don;
    this.quantite = don.soldeDisponible > 0 ? don.soldeDisponible : 1;
    this.erreur.set(null);
  }

  creerAffectation(): void {
    if (!this.donSelectionne) {
      this.erreur.set('Sélectionnez d’abord un don non ciblé.');
      return;
    }
    if (!this.besoinId.trim()) {
      this.erreur.set(
        'L’identifiant du besoin ciblé est requis (RM-11 : catégorie et unité compatibles).',
      );
      return;
    }
    this.erreur.set(null);
    this.succes.set(null);
    this.coordinateurService
      .creerAffectation(this.donSelectionne.id, this.besoinId.trim(), this.quantite)
      .subscribe({
        next: (affectation) => {
          this.succes.set(
            `Affectation créée (${affectation.quantiteAffectee} unité(s)) — en attente de décision du représentant.`,
          );
          this.donSelectionne = null;
          this.besoinId = '';
          this.chargerDons();
        },
        error: (err) => {
          // 409 QUANTITE_DEPASSE / 422 RM-11 : message serveur affiché tel quel.
          this.erreur.set(messageErreurApi(err));
        },
      });
  }

  basculerSelection(affectationId: string): void {
    if (this.selection.has(affectationId)) {
      this.selection.delete(affectationId);
    } else {
      this.selection.add(affectationId);
    }
  }

  chargerOperations(): void {
    this.chargementOperations.set(true);
    this.coordinateurService.listerOperations().subscribe({
      next: (page) => {
        this.operations.set(page.contenu);
        this.chargementOperations.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargementOperations.set(false);
      },
    });
  }

  creerOperation(): void {
    this.erreur.set(null);
    this.coordinateurService
      .creerOperation({
        datePrevue: this.datePrevue ? this.datePrevue : null,
        notes: this.notesOperation ? this.notesOperation : null,
      })
      .subscribe({
        next: (operation) => {
          this.succes.set(`Opération ${operation.reference} créée (PLANIFIEE).`);
          this.datePrevue = '';
          this.notesOperation = '';
          this.chargerOperations();
        },
        error: (err) => this.erreur.set(messageErreurApi(err)),
      });
  }

  regrouperDans(operation: OperationResponse): void {
    if (this.selection.size === 0) {
      this.erreur.set('Cochez au moins une affectation acceptée à regrouper (RM-07).');
      return;
    }
    this.erreur.set(null);
    this.coordinateurService
      .ajouterAffectations(operation.id, [...this.selection])
      .subscribe({
        next: (detail) => {
          this.succes.set(
            `${detail.affectations.length} affectation(s) regroupée(s) dans ${operation.reference}.`,
          );
          this.selection.clear();
          this.chargerDisponibles();
          this.chargerOperations();
        },
        error: (err) => this.erreur.set(messageErreurApi(err)),
      });
  }

  voirDetail(operation: OperationResponse): void {
    this.coordinateurService.getOperation(operation.id).subscribe({
      next: (detail) => (this.operationDetail = detail),
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }

  demarrer(operation: OperationResponse): void {
    this.changerStatut(operation, 'EN_COURS');
  }

  cloturer(operation: OperationResponse): void {
    this.changerStatut(operation, 'CLOTUREE');
  }

  private changerStatut(operation: OperationResponse, statut: OperationResponse['statut']): void {
    this.erreur.set(null);
    this.coordinateurService.changerStatut(operation.id, statut).subscribe({
      next: () => {
        this.succes.set(`Opération ${operation.reference} : statut ${statut}.`);
        this.chargerOperations();
      },
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }
}
