import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AffectationResponse, AffectationsService } from '../affectations.service';
import { ReceptionsService, ReceptionResponse } from '../receptions.service';
import { messageErreurApi } from '../../dons/don-list/don-list';
import { PerimetreNav } from '../../navigation/perimetre-nav';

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
  imports: [CommonModule, FormsModule, PerimetreNav],
  templateUrl: './affectation-receptions.html',
  styleUrl: './affectation-receptions.scss',
})
export class AffectationReceptions implements OnInit {
  private readonly affectationsService = inject(AffectationsService);
  private readonly receptionsService = inject(ReceptionsService);

  protected readonly affectations = signal<AffectationResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);

  /** Saisies de confirmation par affectation, prêtes à l'emploi. */
  protected readonly saisies = new Map<string, SaisieReception>();
  /** Historique chargé par affectation (id → lignes). */
  protected readonly historiques = signal<Map<string, ReceptionResponse[]>>(new Map());

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.affectationsService.mesAffectations().subscribe({
      next: (page) => {
        this.affectations.set(page.contenu);
        this.chargement.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargement.set(false);
      },
    });
  }

  preparerSaisie(affectation: AffectationResponse): void {
    this.saisies.set(affectation.id, {
      quantite: affectation.quantiteAcceptee ?? 0,
      date: new Date().toISOString().substring(0, 10),
      conforme: true,
      commentaire: '',
    });
  }

  confirmer(affectation: AffectationResponse): void {
    const saisie = this.saisies.get(affectation.id);
    if (!saisie) {
      return;
    }
    if (!saisie.quantite || saisie.quantite <= 0) {
      this.erreur.set('La quantité reçue doit être supérieure à 0 (RM-08).');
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
    this.receptionsService
      .confirmerReception(affectation.id, {
        quantiteRecue: saisie.quantite,
        dateReception: saisie.date,
        conforme: saisie.conforme,
        commentaireEcart: saisie.conforme ? null : saisie.commentaire.trim(),
      })
      .subscribe({
        next: (reception) => {
          this.succes.set(
            `Réception enregistrée : cumul ${reception.cumulRecu}, solde restant ${reception.soldeRestant}.`,
          );
          this.voirHistorique(affectation.id);
          this.charger();
        },
        error: (err) => this.erreur.set(messageErreurApi(err)),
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
