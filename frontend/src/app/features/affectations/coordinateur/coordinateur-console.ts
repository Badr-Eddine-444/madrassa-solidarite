import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AffectationResponse, AffectationsService } from '../affectations.service';
import { CoordinateurService, OperationResponse } from '../coordinateur.service';
import {
  BesoinPublic,
  CategorieMateriel,
  DonResponse,
  DonsService,
} from '../../dons/dons.service';
import { messageErreurApi } from '../../dons/don-list/don-list';

/**
 * Écran coordinateur (Sprint 5) : offres non ciblées disponibles (RM-03),
 * création d'affectations don → besoin (RM-05, RM-06, RM-11), regroupement
 * des affectations acceptées dans des opérations (RM-07) et transitions (RM-09).
 *
 * Le besoin ciblé se choisit dans le catalogue réel des besoins publiés chez
 * Badr (Gateway), filtré sur la compatibilité avec le don sélectionné
 * (catégorie par libellé officiel du référentiel + unité identique, RM-11) ;
 * la compatibilité reste de toute façon tranchée par le backend.
 */
@Component({
  selector: 'app-coordinateur-console',
  imports: [CommonModule, FormsModule],
  templateUrl: './coordinateur-console.html',
  styleUrl: './coordinateur-console.scss',
})
export class CoordinateurConsole implements OnInit {
  private readonly coordinateurService = inject(CoordinateurService);
  private readonly affectationsService = inject(AffectationsService);
  private readonly donsService = inject(DonsService);

  // Dons non ciblés
  protected readonly dons = signal<DonResponse[]>([]);
  protected readonly chargementDons = signal(false);

  // Création d'affectation
  protected donSelectionne: DonResponse | null = null;
  protected besoinId = '';
  protected quantite = 1;

  // Référentiel catégories + besoins publiés (Badr) pour le choix du besoin ciblé.
  protected readonly categories = signal<CategorieMateriel[] | null>(null);
  protected readonly besoins = signal<BesoinPublic[] | null>(null);
  protected readonly chargementBesoins = signal(false);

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
  protected readonly creEnCours = signal(false);
  protected readonly operationEnCours = signal(false);
  /** Id de l'opération en cours de transition (démarrer/clôturer/regrouper/détail). */
  protected readonly actionEnCours = signal<string | null>(null);

  /** Libellé officiel du référentiel, sinon le code brut (jamais de mapping inventé). */
  protected categorieLibelle(code: string): string {
    return this.categories()?.find((c) => c.code === code)?.libelle ?? code;
  }

  ngOnInit(): void {
    this.chargerDons();
    this.chargerOperations();
    this.chargerDisponibles();
    this.chargerReferentielBesoins();
  }

  /**
   * Charge le référentiel des catégories et le catalogue des besoins publiés
   * chez Badr. Échecs non bloquants : le champ reste en saisie manuelle et le
   * backend tranche la compatibilité (RM-11) — aucune erreur masquée.
   */
  chargerReferentielBesoins(): void {
    this.donsService.categories().subscribe({
      next: (categories) => this.categories.set(categories),
      error: () => this.categories.set([]),
    });
    this.chargementBesoins.set(true);
    this.donsService.besoinsPublies().subscribe({
      next: (besoins) => {
        this.besoins.set(besoins);
        this.chargementBesoins.set(false);
      },
      error: () => {
        this.besoins.set([]);
        this.chargementBesoins.set(false);
      },
    });
  }

  /**
   * Besoins publiés compatibles avec le don sélectionné (RM-11) : même unité,
   * et catégorie comparée au libellé officiel du référentiel. Si le libellé
   * n'est pas résoluble (référentiel indisponible), le filtre ne s'applique pas
   * et laisse le backend trancher.
   */
  protected besoinsCompatibles(): BesoinPublic[] {
    const don = this.donSelectionne;
    const besoins = this.besoins();
    if (!don || !besoins) {
      return [];
    }
    const libelleDon = this.categories()
      ?.find((c) => c.code === don.categorieCode)
      ?.libelle?.trim()
      .toLowerCase();
    return besoins.filter((b) => {
      if (b.unite !== don.unite) {
        return false;
      }
      if (!libelleDon || !b.categorieLibelle) {
        return true;
      }
      return b.categorieLibelle.trim().toLowerCase() === libelleDon;
    });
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
    this.besoinId = '';
    this.quantite = don.soldeDisponible > 0 ? don.soldeDisponible : 1;
    this.erreur.set(null);
  }

  creerAffectation(): void {
    if (this.creEnCours()) return;
    if (!this.donSelectionne) {
      this.erreur.set('Sélectionnez d’abord un don non ciblé.');
      return;
    }
    if (!this.besoinId.trim()) {
      this.erreur.set(
        'Le besoin ciblé est requis : sélectionnez-le dans la liste des besoins publiés ' +
          '(ou collez son identifiant). RM-11 : catégorie et unité compatibles.',
      );
      return;
    }
    this.erreur.set(null);
    this.succes.set(null);
    this.coordinateurService
      .creerAffectation(this.donSelectionne.id, this.besoinId.trim(), this.quantite)
      .subscribe({
        next: (affectation) => {
          this.creEnCours.set(false);
          this.succes.set(
            `Affectation créée (${affectation.quantiteAffectee} unité(s)) — en attente de décision du représentant.`,
          );
          this.donSelectionne = null;
          this.besoinId = '';
          this.chargerDons();
        },
        error: (err) => {
          this.creEnCours.set(false);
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

  /** Tout cocher / tout décocher les affectations acceptées (regroupement RM-07). */
  toutSelectionner(): void {
    if (this.selection.size === this.disponibles().length) {
      this.selection.clear();
    } else {
      this.disponibles().forEach((a) => this.selection.add(a.id));
    }
  }

  /** Badges alignés sur les enums backend réels (StatutDon, StatutAffectation,
   *  StatutOperation) — aucune valeur inventée, repli neutre sinon. */
  protected badgeClasseDon(statut: string): string {
    switch (statut) {
      case 'DISTRIBUE':
        return 'badge-success';
      case 'PROPOSE':
      case 'AFFECTE':
      case 'PARTIELLEMENT_AFFECTE':
      case 'PARTIELLEMENT_DISTRIBUE':
        return 'badge-info';
      case 'ANNULE':
        return 'badge-danger';
      default:
        return 'badge-neutral';
    }
  }

  protected badgeClasseAffectation(statut: string): string {
    switch (statut) {
      case 'RECUE':
        return 'badge-success';
      case 'PROPOSEE':
      case 'ACCEPTEE':
      case 'PARTIELLEMENT_ACCEPTEE':
      case 'EN_COLLECTE':
      case 'PARTIELLEMENT_RECUE':
        return 'badge-info';
      case 'CONTESTEE':
        return 'badge-warning';
      case 'ANNULEE':
      case 'REFUSEE':
        return 'badge-danger';
      default:
        return 'badge-neutral';
    }
  }

  protected badgeClasseOperation(statut: string): string {
    switch (statut) {
      case 'CLOTUREE':
        return 'badge-success';
      case 'EN_COURS':
        return 'badge-info';
      case 'PLANIFIEE':
        return 'badge-warning';
      default:
        return 'badge-neutral';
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
    if (this.operationEnCours()) return;
    this.operationEnCours.set(true);
    this.erreur.set(null);
    this.coordinateurService
      .creerOperation({
        datePrevue: this.datePrevue ? this.datePrevue : null,
        notes: this.notesOperation ? this.notesOperation : null,
      })
      .subscribe({
        next: (operation) => {
          this.operationEnCours.set(false);
          this.succes.set(`Opération ${operation.reference} créée (PLANIFIEE).`);
          this.datePrevue = '';
          this.notesOperation = '';
          this.chargerOperations();
        },
        error: (err) => {
          this.operationEnCours.set(false);
          this.erreur.set(messageErreurApi(err));
        },
      });
  }

  regrouperDans(operation: OperationResponse): void {
    if (this.actionEnCours()) return;
    if (this.selection.size === 0) {
      this.erreur.set('Cochez au moins une affectation acceptée à regrouper (RM-07).');
      return;
    }
    this.actionEnCours.set(operation.id);
    this.erreur.set(null);
    this.coordinateurService
      .ajouterAffectations(operation.id, [...this.selection])
      .subscribe({
        next: (detail) => {
          this.actionEnCours.set(null);
          this.succes.set(
            `${detail.affectations.length} affectation(s) regroupée(s) dans ${operation.reference}.`,
          );
          this.selection.clear();
          this.chargerDisponibles();
          this.chargerOperations();
        },
        error: (err) => {
          this.actionEnCours.set(null);
          this.erreur.set(messageErreurApi(err));
        },
      });
  }

  voirDetail(operation: OperationResponse): void {
    if (this.actionEnCours()) return;
    this.actionEnCours.set(operation.id);
    this.coordinateurService.getOperation(operation.id).subscribe({
      next: (detail) => {
        this.actionEnCours.set(null);
        this.operationDetail = detail;
      },
      error: (err) => {
        this.actionEnCours.set(null);
        this.erreur.set(messageErreurApi(err));
      },
    });
  }

  demarrer(operation: OperationResponse): void {
    this.changerStatut(operation, 'EN_COURS');
  }

  cloturer(operation: OperationResponse): void {
    this.changerStatut(operation, 'CLOTUREE');
  }

  private changerStatut(operation: OperationResponse, statut: OperationResponse['statut']): void {
    if (this.actionEnCours()) return;
    this.actionEnCours.set(operation.id);
    this.erreur.set(null);
    this.coordinateurService.changerStatut(operation.id, statut).subscribe({
      next: () => {
        this.actionEnCours.set(null);
        this.succes.set(`Opération ${operation.reference} : statut ${statut}.`);
        this.chargerOperations();
      },
      error: (err) => {
        this.actionEnCours.set(null);
        this.erreur.set(messageErreurApi(err));
      },
    });
  }
}
