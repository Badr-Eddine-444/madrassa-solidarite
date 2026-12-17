import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { AffectationResponse, AffectationsService } from '../affectations.service';
import { ReceptionsService, ReceptionResponse } from '../receptions.service';
import { messageErreurApi } from '../../dons/don-list/don-list';

interface SaisieReception {
  quantite: number;
  date: string;
  conforme: boolean;
  commentaire: string;
}

/**
 * Écran représentant (Sprint 5) : affectations actives de sa structure et
 * confirmations de réception (RM-08). Seul le représentant destinataire
 * confirme (§3.5) ; l'historique est append-only (cumul/solde côté serveur).
 */
@Component({
  selector: 'app-affectation-receptions',
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './affectation-receptions.html',
  styleUrl: './affectation-receptions.scss',
})
export class AffectationReceptions implements OnInit {
  private readonly affectationsService = inject(AffectationsService);
  private readonly receptionsService = inject(ReceptionsService);
  private readonly authService = inject(AuthService);

  protected readonly affectations = signal<AffectationResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);
  protected readonly envois = signal<ReadonlySet<string>>(new Set());
  protected page = 0;
  protected totalPages = 0;

  /** REPRESENTANT sans structure bénéficiaire : aucune réception possible (RM-08). */
  protected readonly structureManquante = computed(
    () => this.authService.hasAnyRole(['REPRESENTANT']) && !this.authService.currentUser()?.structureId,
  );

  /** Saisies de confirmation par affectation, prêtes à l'emploi. */
  protected readonly saisies = new Map<string, SaisieReception>();
  /** Historique chargé par affectation (id → lignes). */
  protected readonly historiques = signal<Map<string, ReceptionResponse[]>>(new Map());

  ngOnInit(): void {
    this.charger();
  }

  /** Badge de statut aligné sur le design system collectif (valeurs réelles
   *  de StatutAffectation côté backend, aucun statut inventé). */
  protected badgeClasse(statut: string): string {
    switch (statut) {
      case 'RECUE':
        return 'badge-success';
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

  charger(): void {
    if (this.structureManquante()) {
      // Règle métier : le backend refuse toute réception sans structure
      // (ReceptionService.confirmer → 403). On explique plutôt que d'appeler.
      this.erreur.set(null);
      this.chargement.set(false);
      return;
    }
    this.chargement.set(true);
    this.erreur.set(null);
    this.affectationsService.mesAffectations(this.page).subscribe({
      next: (page) => {
        this.affectations.set(page.contenu);
        this.totalPages = page.totalPages;
        this.chargement.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargement.set(false);
      },
    });
  }

  changerPage(delta: number): void {
    const cible = this.page + delta;
    if (this.chargement() || cible < 0 || cible >= this.totalPages) return;
    this.page = cible;
    this.charger();
  }

  preparerSaisie(affectation: AffectationResponse): void {
    this.saisies.set(affectation.id, {
      // Le cumul n'est pas présent dans AffectationResponse : ne jamais
      // préremplir le total accepté après une livraison partielle.
      quantite: 1,
      date: new Date().toISOString().substring(0, 10),
      conforme: true,
      commentaire: '',
    });
  }

  confirmer(affectation: AffectationResponse): void {
    if (this.envois().has(affectation.id)) return;
    const saisie = this.saisies.get(affectation.id);
    if (!saisie) {
      return;
    }
    if (!Number.isInteger(saisie.quantite) || saisie.quantite <= 0) {
      this.erreur.set('La quantité reçue doit être un nombre entier supérieur à 0 (RM-08).');
      return;
    }
    if (!saisie.date) {
      this.erreur.set('La date de réception est obligatoire (RM-08).');
      return;
    }
    if (!saisie.conforme && !saisie.commentaire.trim()) {
      this.erreur.set(
        'Le commentaire d’écart est obligatoire lorsque le matériel est non conforme (§7.2).',
      );
      return;
    }
    this.erreur.set(null);
    this.succes.set(null);
    this.envois.update((ids) => new Set([...ids, affectation.id]));
    this.receptionsService
      .confirmerReception(affectation.id, {
        quantiteRecue: saisie.quantite,
        dateReception: saisie.date,
        conforme: saisie.conforme,
        commentaireEcart: saisie.conforme ? null : saisie.commentaire.trim(),
      })
      .subscribe({
        next: (reception) => {
          this.terminerEnvoi(affectation.id);
          this.saisies.delete(affectation.id);
          this.succes.set(
            `Réception enregistrée : cumul ${reception.cumulRecu}, solde restant ${reception.soldeRestant}.`,
          );
          this.voirHistorique(affectation.id);
          this.charger();
        },
        error: (err) => {
          this.terminerEnvoi(affectation.id);
          this.erreur.set(messageErreurApi(err));
        },
      });
  }

  private terminerEnvoi(id: string): void {
    this.envois.update((ids) => {
      const maj = new Set(ids);
      maj.delete(id);
      return maj;
    });
  }

  /** Historique append-only de l'affectation (cumul/solde calculés côté serveur). */
  voirHistorique(affectationId: string): void {
    this.receptionsService.historique(affectationId).subscribe({
      next: (page) => {
        const maj = new Map(this.historiques());
        maj.set(affectationId, page.contenu);
        this.historiques.set(maj);
      },
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }

  /** Entrées de l'historique pour le template (ordre d'insertion). */
  get historiqueEntrees(): Array<[string, ReceptionResponse[]]> {
    return [...this.historiques().entries()];
  }
}
