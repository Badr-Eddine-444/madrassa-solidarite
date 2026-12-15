import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import { DonCreationRequest, DonResponse, DonsService } from '../dons.service';
import { PerimetreNav } from '../../navigation/perimetre-nav';

/**
 * Écran donateur (Sprint 4) : proposer un don (RM-03), suivre ses dons avec
 * quantités/solde (RM-06) et annuler un don avec motif obligatoire (§7.2).
 */
@Component({
  selector: 'app-don-list',
  imports: [CommonModule, FormsModule, PerimetreNav],
  templateUrl: './don-list.html',
  styleUrl: './don-list.scss',
})
export class DonList implements OnInit {
  private readonly donsService = inject(DonsService);

  protected readonly dons = signal<DonResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);

  /** Modèle du formulaire de proposition. */
  protected proposition: DonCreationRequest = {
    categorieCode: '',
    quantiteProposee: 1,
    unite: 'piece',
    besoinCibleId: null,
    etatDescriptif: '',
  };

  /** Annulation en cours : id du don sélectionné et motif saisi. */
  protected donEnAnnulation: string | null = null;
  protected motifAnnulation = '';

  ngOnInit(): void {
    this.chargerMesDons();
  }

  chargerMesDons(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.donsService.mesDons().subscribe({
      next: (page) => {
        this.dons.set(page.contenu);
        this.chargement.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargement.set(false);
      },
    });
  }

  proposer(): void {
    this.erreur.set(null);
    this.succes.set(null);
    const demande: DonCreationRequest = {
      categorieCode: this.proposition.categorieCode.trim(),
      quantiteProposee: this.proposition.quantiteProposee,
      unite: this.proposition.unite.trim(),
      besoinCibleId: this.proposition.besoinCibleId?.trim() ? this.proposition.besoinCibleId.trim() : null,
      etatDescriptif: this.proposition.etatDescriptif?.trim() ? this.proposition.etatDescriptif.trim() : null,
    };
    this.donsService.proposerDon(demande).subscribe({
      next: () => {
        this.succes.set('Don proposé avec succès.');
        this.proposition = {
          categorieCode: '',
          quantiteProposee: 1,
          unite: 'piece',
          besoinCibleId: null,
          etatDescriptif: '',
        };
        this.chargerMesDons();
      },
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }

  demanderAnnulation(id: string): void {
    this.donEnAnnulation = id;
    this.motifAnnulation = '';
    this.erreur.set(null);
  }

  confirmerAnnulation(id: string): void {
    if (!this.motifAnnulation.trim()) {
      this.erreur.set("Le motif d'annulation est obligatoire.");
      return;
    }
    this.erreur.set(null);
    this.donsService.annulerDon(id, this.motifAnnulation.trim()).subscribe({
      next: () => {
        this.succes.set('Don annulé.');
        this.donEnAnnulation = null;
        this.chargerMesDons();
      },
      error: (err) => this.erreur.set(messageErreurApi(err)),
    });
  }

  annulerSaisieAnnulation(): void {
    this.donEnAnnulation = null;
    this.motifAnnulation = '';
  }
}

/**
 * Extrait le message du ProblemDetail Spring (champ `detail`), sinon HTTP status.
 *
 * Cas particulier (diagnostic 2026-12-15) : une réponse 2xx non-JSON (ex. le
 * fallback SPA du dev-server sert du HTML quand `/api` n'est pas proxifié vers
 * la Gateway) arrive en `HttpErrorResponse` avec `status` 2xx et `error` = la
 * chaîne HTML. On le signale explicitement plutôt que « Erreur HTTP 200 ».
 */
export function messageErreurApi(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { detail?: string; message?: string } | string | null;
    if (typeof body === 'string') {
      const apercu = body.trim().slice(0, 60);
      return `Réponse non JSON (HTTP ${err.status}) — réponse reçue : « ${apercu} » ` +
        `(vérifiez le proxy /api vers la Gateway :8080 et ses routes)`;
    }
    return body?.detail ?? body?.message ?? `Erreur HTTP ${err.status}`;
  }
  return 'Erreur inattendue';
}
