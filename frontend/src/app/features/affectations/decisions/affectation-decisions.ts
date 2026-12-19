import { Component, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { Besoin } from '../../besoins/besoin.models';
import { BesoinService } from '../../besoins/besoin.service';
import { messageErreurApi } from '../../dons/don-list/don-list';
import {
  AffectationResponse,
  AffectationsService,
  DecisionRequest,
} from '../affectations.service';

/**
 * Écran représentant de structure (Sprint 4) : affectations en attente de
 * décision pour sa structure (RM-04) — acceptation totale, partielle
 * (modale bornée) ou refus motivé (modale avec motif obligatoire).
 */
@Component({
  selector: 'app-affectation-decisions',
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './affectation-decisions.html',
  styleUrl: './affectation-decisions.scss',
})
export class AffectationDecisions implements OnInit {
  private readonly affectationsService = inject(AffectationsService);
  private readonly besoinService = inject(BesoinService);
  private readonly authService = inject(AuthService);

  protected readonly affectations = signal<AffectationResponse[]>([]);
  protected readonly besoinsMap = signal<Map<string, Besoin>>(new Map());
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);
  protected readonly decisionEnCours = signal<string | null>(null);

  /** Modales de décision (acceptation partielle / refus motivé). */
  protected readonly affectationPartielle = signal<AffectationResponse | null>(null);
  protected readonly affectationRefus = signal<AffectationResponse | null>(null);
  protected quantitePartielleSaisie: number | null = null;
  protected motifRefusSaisi = '';
  protected readonly erreurChampModale = signal<string | null>(null);
  protected readonly erreurModaleApi = signal<string | null>(null);

  /** REPRESENTANT sans structure bénéficiaire : aucune décision possible (RM-04). */
  protected readonly structureManquante = computed(
    () => this.authService.hasAnyRole(['REPRESENTANT']) && !this.authService.currentUser()?.structureId,
  );

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    if (this.structureManquante()) {
      // Règle métier : le backend refuse toute décision sans structure
      // (AffectationService.decider → 403). Inutile d'appeler l'API : on
      // explique la marche à suivre (rattachement par un administrateur).
      this.erreur.set(null);
      this.chargement.set(false);
      return;
    }
    this.chargement.set(true);
    this.erreur.set(null);
    this.chargerBesoins();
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

  private chargerBesoins(): void {
    if (this.authService.currentUser()?.structureId) {
      this.besoinService.getMesBesoins().subscribe({
        next: (besoins) => this.enregistrerBesoins(besoins),
        error: () => this.chargerBesoinsPublics(),
      });
      return;
    }
    this.chargerBesoinsPublics();
  }

  private chargerBesoinsPublics(): void {
    this.besoinService.getPublicBesoins({}, 0, 100).subscribe({
      next: (page) => this.enregistrerBesoins(page.content ?? []),
      error: () => {
        // Repli non bloquant : l'ID court sera affiché si les besoins sont indisponibles.
      },
    });
  }

  private enregistrerBesoins(besoins: Besoin[]): void {
    const map = new Map<string, Besoin>();
    for (const besoin of besoins) {
      map.set(besoin.id, besoin);
    }
    this.besoinsMap.set(map);
  }

  protected besoinInfo(besoinId: string): Besoin | undefined {
    return this.besoinsMap().get(besoinId);
  }

  protected titreBesoin(besoinId: string): string {
    return this.besoinInfo(besoinId)?.titre ?? `Besoin #${besoinId.slice(0, 8)}`;
  }

  protected categorieBesoin(besoinId: string): string | null {
    return this.besoinInfo(besoinId)?.categorieLibelle ?? null;
  }

  protected uniteBesoin(besoinId: string): string {
    return this.besoinInfo(besoinId)?.unite || 'unités';
  }

  protected libelleAffecte(besoinId: string, quantite: number): string {
    const unite = this.uniteBesoin(besoinId).toLowerCase();
    const feminin = unite.startsWith('unité') || unite.startsWith('unite');
    if (feminin) {
      return quantite > 1 ? 'affectées' : 'affectée';
    }
    return quantite > 1 ? 'affectés' : 'affecté';
  }

  accepter(affectation: AffectationResponse): void {
    this.decider(affectation.id, { decision: 'ACCEPTEE' }, false);
  }

  ouvrirModalePartielle(affectation: AffectationResponse): void {
    this.affectationRefus.set(null);
    this.affectationPartielle.set(affectation);
    this.quantitePartielleSaisie = null;
    this.erreurChampModale.set(null);
    this.erreurModaleApi.set(null);
  }

  onQuantitePartielleChange(valeur: number | string | null): void {
    this.quantitePartielleSaisie = valeur === '' || valeur === null ? null : Number(valeur);
    if (this.erreurChampModale()) {
      this.erreurChampModale.set(null);
    }
  }

  confirmerAcceptationPartielle(): void {
    const affectation = this.affectationPartielle();
    if (!affectation || this.decisionEnCours()) return;

    const maxAutorise = affectation.quantiteAffectee - 1;
    const quantite = this.quantitePartielleSaisie;
    if (
      quantite === null ||
      !Number.isInteger(quantite) ||
      quantite < 1 ||
      quantite > maxAutorise
    ) {
      this.erreurChampModale.set(
        `La quantité doit être un nombre entier compris entre 1 et ${maxAutorise}.`,
      );
      return;
    }

    this.erreurChampModale.set(null);
    this.erreurModaleApi.set(null);
    this.decider(
      affectation.id,
      { decision: 'PARTIELLEMENT_ACCEPTEE', quantiteAcceptee: quantite },
      true,
    );
  }

  ouvrirModaleRefus(affectation: AffectationResponse): void {
    this.affectationPartielle.set(null);
    this.affectationRefus.set(affectation);
    this.motifRefusSaisi = '';
    this.erreurChampModale.set(null);
    this.erreurModaleApi.set(null);
  }

  onMotifRefusChange(valeur: string): void {
    this.motifRefusSaisi = valeur;
    if (this.erreurChampModale() && valeur.trim()) {
      this.erreurChampModale.set(null);
    }
  }

  confirmerRefus(): void {
    const affectation = this.affectationRefus();
    if (!affectation || this.decisionEnCours()) return;

    const motif = this.motifRefusSaisi.trim();
    if (!motif) {
      this.erreurChampModale.set('Le motif du refus est obligatoire.');
      return;
    }

    this.erreurChampModale.set(null);
    this.erreurModaleApi.set(null);
    this.decider(affectation.id, { decision: 'REFUSEE', motif }, true);
  }

  fermerModales(): void {
    if (this.decisionEnCours()) return;
    this.affectationPartielle.set(null);
    this.affectationRefus.set(null);
    this.quantitePartielleSaisie = null;
    this.motifRefusSaisi = '';
    this.erreurChampModale.set(null);
    this.erreurModaleApi.set(null);
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.affectationPartielle() || this.affectationRefus()) {
      this.fermerModales();
    }
  }

  private decider(id: string, demande: DecisionRequest, depuisModale: boolean): void {
    if (this.decisionEnCours()) return;
    this.decisionEnCours.set(id);
    if (!depuisModale) {
      this.erreur.set(null);
    }
    this.succes.set(null);
    this.affectationsService.decider(id, demande).subscribe({
      next: () => {
        this.decisionEnCours.set(null);
        if (depuisModale) {
          this.fermerModales();
        }
        this.succes.set('Décision enregistrée.');
        this.charger();
      },
      error: (err) => {
        this.decisionEnCours.set(null);
        const msg = messageErreurApi(err);
        if (depuisModale) {
          this.erreurModaleApi.set(msg);
        } else {
          this.erreur.set(msg);
        }
      },
    });
  }
}
