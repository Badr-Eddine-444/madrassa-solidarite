import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import {
  AffectationResponse,
  AffectationsService,
  DecisionRequest,
} from '../affectations.service';
import { messageErreurApi } from '../../dons/don-list/don-list';
import { PerimetreNav } from '../../navigation/perimetre-nav';

/**
 * Écran représentant de structure (Sprint 4) : affectations en attente de
 * décision pour sa structure (RM-04) — acceptation totale, partielle
 * (quantité bornée côté serveur) ou refus motivé (motif obligatoire).
 */
@Component({
  selector: 'app-affectation-decisions',
  imports: [CommonModule, FormsModule, PerimetreNav],
  templateUrl: './affectation-decisions.html',
  styleUrl: './affectation-decisions.scss',
})
export class AffectationDecisions implements OnInit {
  private readonly affectationsService = inject(AffectationsService);

  protected readonly affectations = signal<AffectationResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);

  /** Saisies par affectation : quantité acceptée (partiel) et motif (refus). */
  protected quantitePartielle = new Map<string, number>();
  protected motifRefus = new Map<string, string>();

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.affectationsService.aDecider().subscribe({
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

  accepter(affectation: AffectationResponse): void {
    this.decider(affectation.id, { decision: 'ACCEPTEE' });
  }

  accepterPartiellement(affectation: AffectationResponse): void {
    const quantite = this.quantitePartielle.get(affectation.id);
    if (quantite === undefined || quantite <= 0 || quantite >= affectation.quantiteAffectee) {
      this.erreur.set(
        `Acceptation partielle : la quantité doit être entre 1 et ${affectation.quantiteAffectee - 1}.`,
      );
      return;
    }
    this.decider(affectation.id, {
      decision: 'PARTIELLEMENT_ACCEPTEE',
      quantiteAcceptee: quantite,
    });
  }

  refuser(affectation: AffectationResponse): void {
    const motif = this.motifRefus.get(affectation.id)?.trim();
    if (!motif) {
      this.erreur.set('Le motif du refus est obligatoire (RM-04).');
      return;
    }
    this.decider(affectation.id, { decision: 'REFUSEE', motif });
  }

  private decider(id: string, demande: DecisionRequest): void {
    this.erreur.set(null);
    this.succes.set(null);
    this.affectationsService.decider(id, demande).subscribe({
      next: () => {
        this.succes.set('Décision enregistrée.');
        this.charger();
      },
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }
}
