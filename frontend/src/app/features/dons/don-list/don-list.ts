import { Component, HostListener, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
import {
  BesoinPublic,
  CategorieMateriel,
  DonCreationRequest,
  DonResponse,
  DonsService,
} from '../dons.service';

/**
 * Écran donateur (Sprint 4) : proposer un don (RM-03) via modale, suivre ses
 * dons avec quantités/solde (RM-06) et annuler un don avec motif obligatoire (§7.2).
 */
@Component({
  selector: 'app-don-list',
  imports: [CommonModule, FormsModule],
  templateUrl: './don-list.html',
  styleUrl: './don-list.scss',
})
export class DonList implements OnInit {
  private readonly donsService = inject(DonsService);

  protected readonly dons = signal<DonResponse[]>([]);
  protected readonly chargement = signal(false);
  protected readonly erreur = signal<string | null>(null);
  protected readonly erreurModale = signal<string | null>(null);
  protected readonly erreurMotifAnnulation = signal<string | null>(null);
  protected readonly erreurAnnulationApi = signal<string | null>(null);
  protected readonly succes = signal<string | null>(null);
  protected readonly modaleOuverte = signal(false);

  /** Filtres + pagination de la liste (même structure que la page Besoins). */
  protected readonly statuts: string[] = [
    'PROPOSE',
    'PARTIELLEMENT_AFFECTE',
    'AFFECTE',
    'PARTIELLEMENT_DISTRIBUE',
    'DISTRIBUE',
    'ANNULE',
  ];
  protected filtreStatut = '';
  protected page = 0;
  protected readonly taillePage = 10;
  protected totalElements = 0;
  protected totalPages = 0;

  /** Libellés lisibles des statuts du cycle de vie d'un don (aucun mapping inventé :
   *  uniquement les valeurs réelles du backend, reformattées pour l'UI). */
  private static readonly LIBELLES_STATUTS: Record<string, string> = {
    PROPOSE: 'Proposé',
    PARTIELLEMENT_AFFECTE: 'Partiellement affecté',
    AFFECTE: 'Affecté',
    PARTIELLEMENT_ACCEPTE: 'Partiellement accepté',
    PARTIELLEMENT_DISTRIBUE: 'Partiellement distribué',
    DISTRIBUE: 'Distribué',
    ANNULE: 'Annulé',
  };

  protected statutLibelle(statut: string): string {
    return DonList.LIBELLES_STATUTS[statut] ?? statut;
  }

  /** Modèle du formulaire de proposition. */
  protected proposition: DonCreationRequest = {
    categorieCode: '',
    quantiteProposee: 1,
    unite: 'piece',
    besoinCibleId: null,
    etatDescriptif: '',
  };

  /** Annulation en cours : don sélectionné et motif saisi. */
  protected readonly donEnAnnulation = signal<DonResponse | null>(null);
  protected motifAnnulation = '';

  /** Référentiel réel des catégories (backend), null tant que non chargé ou en échec. */
  protected readonly categories = signal<CategorieMateriel[] | null>(null);

  /** Besoins publiés proposables en sélecteur (backend de Badr, lecture publique). */
  protected readonly besoins = signal<BesoinPublic[] | null>(null);

  /** Code de catégorie sélectionné (signal synchronisé avec le formulaire pour le filtrage réactif). */
  private readonly categorieCodeSelectionnee = signal('');

  /** Besoins publiés filtrés dynamiquement selon la catégorie sélectionnée. */
  protected readonly besoinsFiltres = computed<BesoinPublic[]>(() => {
    const publies = (this.besoins() ?? []).filter((b) => !b.statut || b.statut === 'PUBLIE');
    const code = this.categorieCodeSelectionnee().trim();
    if (!code) {
      return publies;
    }
    const categorie = this.categories()?.find((c) => c.code === code) ?? null;
    const cible = normaliserTexte(categorie ? categorie.libelle : code.replace(/_/g, ' '));
    return publies.filter(
      (b) => !!b.categorieLibelle && normaliserTexte(b.categorieLibelle) === cible
    );
  });

  /** État d'envoi du formulaire (bouton : chargement / désactivé). */
  protected readonly envoiEnCours = signal(false);
  protected readonly annulationEnCours = signal(false);

  /**
   * Statistiques « Mes dons » sur données réelles : une page élargie du backend
   * sert à calculer les tuiles d'impact. Non bloquant en cas d'échec.
   */
  protected readonly stats = signal<DonResponse[]>([]);
  protected readonly statsTotal = signal(0);
  protected readonly statsTronquees = signal(false);

  protected readonly statActifs = computed(() => this.stats().filter((d) => d.statut !== 'ANNULE').length);
  protected readonly statProposee = computed(() => this.stats().reduce((s, d) => s + d.quantiteProposee, 0));
  protected readonly statRecue = computed(() => this.stats().reduce((s, d) => s + d.quantiteRecue, 0));
  protected readonly statSolde = computed(() => this.stats().reduce((s, d) => s + d.soldeDisponible, 0));

  ouvrirModale(): void {
    this.erreurModale.set(null);
    this.modaleOuverte.set(true);
  }

  fermerModale(): void {
    if (this.envoiEnCours()) {
      return;
    }
    this.erreurModale.set(null);
    this.modaleOuverte.set(false);
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.donEnAnnulation()) {
      this.annulerSaisieAnnulation();
    } else if (this.modaleOuverte()) {
      this.fermerModale();
    }
  }

  /** Catégorie choisie dans le référentiel (dérive l'unité par défaut). */
  protected categorieChoisie(): CategorieMateriel | null {
    return this.categories()?.find((c) => c.code === this.proposition.categorieCode) ?? null;
  }

  /** Libellé officiel du référentiel, sinon le code brut (jamais de mapping inventé). */
  protected categorieLibelle(code: string): string {
    return this.categories()?.find((c) => c.code === code)?.libelle ?? code;
  }

  /** Titre du besoin ciblé (catalogue Badr), sinon null → « offre libre ». */
  protected besoinTitre(id: string | null): string | null {
    if (!id) {
      return null;
    }
    return this.besoins()?.find((b) => b.id === id)?.titre ?? null;
  }

  /** Progression réelle du don : quantité réceptionnée / quantité proposée. */
  protected progressionDon(don: DonResponse): number {
    if (!don.quantiteProposee) {
      return 0;
    }
    return Math.min(100, Math.round((don.quantiteRecue / don.quantiteProposee) * 100));
  }

  protected fillClasseDon(don: DonResponse): string {
    if (don.quantiteProposee > 0 && don.quantiteRecue >= don.quantiteProposee) {
      return 'fill-complete';
    }
    return don.quantiteRecue > 0 ? 'fill-partial' : '';
  }

  /** Badge de statut aligné sur StatutDon (backend) — valeurs réelles uniquement. */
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

  ngOnInit(): void {
    this.chargerMesDons();
    this.chargerCategories();
    this.chargerBesoins();
    this.chargerStats();
  }

  /** Tuiles d'impact : agrégats calculés sur les dons réels du donateur. */
  chargerStats(): void {
    this.donsService.mesDons(undefined, 0, 500).subscribe({
      next: (page) => {
        this.stats.set(page.contenu);
        this.statsTotal.set(page.totalElements);
        this.statsTronquees.set(page.totalElements > page.contenu.length);
      },
      error: () => this.stats.set([]),
    });
  }

  /** Référentiel des catégories actives (backend) — échec non bloquant : saisie libre en repli. */
  chargerCategories(): void {
    this.donsService.categories().subscribe({
      next: (categories) => this.categories.set(categories),
      error: () => this.categories.set([]),
    });
  }

  /**
   * Besoins publiés chez Badr pour le sélecteur « besoin ciblé ».
   * Échec non bloquant : le champ repasse en saisie UUID libre.
   */
  chargerBesoins(): void {
    this.donsService.besoinsPublies().subscribe({
      next: (besoins) => this.besoins.set(besoins),
      error: () => this.besoins.set([]),
    });
  }

  /** Au choix d'une catégorie, l'unité par défaut est préremplie et un besoin ciblé incompatible est réinitialisé. */
  onCategorieChange(code: string): void {
    this.proposition.categorieCode = code;
    this.categorieCodeSelectionnee.set(code);
    const categorie = this.categorieChoisie();
    if (categorie) {
      this.proposition.unite = categorie.uniteReference;
    }
    if (this.proposition.besoinCibleId) {
      const compatible = this.besoinsFiltres().some((b) => b.id === this.proposition.besoinCibleId);
      if (!compatible) {
        this.proposition.besoinCibleId = null;
      }
    }
  }

  chargerMesDons(): void {
    this.chargement.set(true);
    this.erreur.set(null);
    this.donsService.mesDons(this.filtreStatut || undefined, this.page, this.taillePage).subscribe({
      next: (page) => {
        this.dons.set(page.contenu);
        this.totalElements = page.totalElements;
        this.totalPages = page.totalPages;
        if (this.page >= page.totalPages && page.totalPages > 0) {
          this.page = page.totalPages - 1;
          this.chargerMesDons();
          return;
        }
        this.chargement.set(false);
      },
      error: (err) => {
        this.erreur.set(messageErreurApi(err));
        this.chargement.set(false);
      },
    });
  }

  appliquerFiltres(): void {
    this.page = 0;
    this.chargerMesDons();
  }

  reinitialiserFiltres(): void {
    this.filtreStatut = '';
    this.page = 0;
    this.chargerMesDons();
  }

  pagePrecedente(): void {
    if (this.page > 0) {
      this.page -= 1;
      this.chargerMesDons();
    }
  }

  pageSuivante(): void {
    if (this.page + 1 < this.totalPages) {
      this.page += 1;
      this.chargerMesDons();
    }
  }

  proposer(): void {
    if (this.envoiEnCours()) {
      return;
    }
    // Défense client en complément du ngForm : le backend exige RM-03
    // (quantité entière ≥ 1, catégorie et unité non vides).
    const quantite = Number(this.proposition.quantiteProposee);
    if (!Number.isInteger(quantite) || quantite < 1) {
      this.erreurModale.set('La quantité proposée doit être un nombre entier ≥ 1 (RM-03).');
      return;
    }
    if (!this.proposition.categorieCode.trim() || !this.proposition.unite.trim()) {
      this.erreurModale.set('La catégorie et l’unité sont obligatoires (RM-03).');
      return;
    }
    this.erreurModale.set(null);
    this.erreur.set(null);
    this.succes.set(null);
    this.envoiEnCours.set(true);
    const demande: DonCreationRequest = {
      categorieCode: this.proposition.categorieCode.trim(),
      quantiteProposee: quantite,
      unite: this.proposition.unite.trim(),
      besoinCibleId: this.proposition.besoinCibleId?.trim() ? this.proposition.besoinCibleId.trim() : null,
      etatDescriptif: this.proposition.etatDescriptif?.trim() ? this.proposition.etatDescriptif.trim() : null,
    };
    this.donsService.proposerDon(demande).subscribe({
      next: () => {
        this.succes.set('Don proposé avec succès. Le coordinateur pourra le rapprocher d’un besoin.');
        this.envoiEnCours.set(false);
        this.proposition = {
          categorieCode: '',
          quantiteProposee: 1,
          unite: 'piece',
          besoinCibleId: null,
          etatDescriptif: '',
        };
        this.categorieCodeSelectionnee.set('');
        this.erreurModale.set(null);
        this.modaleOuverte.set(false);
        this.chargerMesDons();
        this.chargerStats();
      },
      error: (err) => {
        this.envoiEnCours.set(false);
        this.erreurModale.set(messageErreurApi(err));
      },
    });
  }

  demanderAnnulation(don: DonResponse): void {
    this.donEnAnnulation.set(don);
    this.motifAnnulation = '';
    this.erreurMotifAnnulation.set(null);
    this.erreurAnnulationApi.set(null);
  }

  onMotifAnnulationChange(valeur: string): void {
    this.motifAnnulation = valeur;
    if (this.erreurMotifAnnulation() && valeur.trim()) {
      this.erreurMotifAnnulation.set(null);
    }
  }

  confirmerAnnulation(): void {
    const don = this.donEnAnnulation();
    if (!don || this.annulationEnCours()) return;
    if (!this.motifAnnulation.trim()) {
      this.erreurMotifAnnulation.set("Le motif d'annulation est obligatoire.");
      return;
    }
    this.erreurMotifAnnulation.set(null);
    this.erreurAnnulationApi.set(null);
    this.annulationEnCours.set(true);
    this.donsService.annulerDon(don.id, this.motifAnnulation.trim()).subscribe({
      next: () => {
        this.annulationEnCours.set(false);
        this.succes.set('Don annulé.');
        this.donEnAnnulation.set(null);
        this.motifAnnulation = '';
        this.chargerMesDons();
        this.chargerStats();
      },
      error: (err) => {
        this.annulationEnCours.set(false);
        this.erreurAnnulationApi.set(messageErreurApi(err));
      },
    });
  }

  annulerSaisieAnnulation(): void {
    if (this.annulationEnCours()) return;
    this.donEnAnnulation.set(null);
    this.motifAnnulation = '';
    this.erreurMotifAnnulation.set(null);
    this.erreurAnnulationApi.set(null);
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

function normaliserTexte(valeur: string): string {
  return valeur
    .trim()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
}
