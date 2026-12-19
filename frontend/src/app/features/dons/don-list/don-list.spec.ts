import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../../environments/environment';
import { routes } from '../../../app.routes';
import { DonResponse } from '../dons.service';

import { DonList, messageErreurApi } from './don-list';

function createSampleDon(overrides: Partial<DonResponse> = {}): DonResponse {
  return {
    id: 'don-1',
    donateurId: 'user-1',
    besoinCibleId: null,
    categorieCode: 'CAHIERS',
    quantiteProposee: 10,
    quantiteAcceptee: 4,
    quantiteAffectee: 5,
    quantiteRecue: 2,
    soldeDisponible: 5,
    unite: 'cahiers',
    etatDescriptif: 'Neufs',
    statut: 'PROPOSE',
    dateCreation: '2026-12-10T10:00:00Z',
    dateAnnulation: null,
    motifAnnulation: null,
    ...overrides,
  };
}

describe('DonList', () => {
  let component: DonList;
  let fixture: ComponentFixture<DonList>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DonList],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DonList);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    // Vide les appels de chargement initiaux éventuels laissés en attente par les tests synchrones.
    httpMock.match(() => true);
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('messageErreurApi signale une réponse 200 non JSON au lieu de « Erreur HTTP 200 »', () => {
    const err = new HttpErrorResponse({
      status: 200,
      error: '<!doctype html><html lang="en"><head>…',
      url: 'http://localhost:8080/api/v1/dons/mes-dons',
    });
    expect(messageErreurApi(err)).toContain('Réponse non JSON (HTTP 200)');
    expect(messageErreurApi(err)).not.toBe('Erreur HTTP 200');
  });

  it('messageErreurApi conserve le detail ProblemDetail sur vraie erreur API', () => {
    const err = new HttpErrorResponse({
      status: 409,
      error: { detail: 'Quantité supérieure au solde — RM-06' },
      url: 'http://localhost:8080/api/v1/affectations',
    });
    expect(messageErreurApi(err)).toBe('Quantité supérieure au solde — RM-06');
  });

  it('statutLibelle reformate les statuts du backend sans en inventer', () => {
    const cmp = component as unknown as { statutLibelle: (s: string) => string };
    expect(cmp.statutLibelle('PROPOSE')).toBe('Proposé');
    expect(cmp.statutLibelle('PARTIELLEMENT_AFFECTE')).toBe('Partiellement affecté');
    expect(cmp.statutLibelle('ANNULE')).toBe('Annulé');
    // Statut inconnu : le code brut est affiché tel quel.
    expect(cmp.statutLibelle('STATUT_INCONNU')).toBe('STATUT_INCONNU');
  });

  it("affiche l'en-tête, les 4 KPI, les filtres et la liste dans le bon ordre", () => {
    const cmp = component as unknown as {
      chargement: { set: (v: boolean) => void };
      dons: { set: (v: DonResponse[]) => void };
      stats: { set: (v: DonResponse[]) => void };
      statsTotal: { set: (v: number) => void };
      totalElements: number;
      totalPages: number;
    };

    const don = createSampleDon();
    cmp.chargement.set(false);
    cmp.dons.set([don]);
    cmp.stats.set([don]);
    cmp.statsTotal.set(1);
    cmp.totalElements = 1;
    cmp.totalPages = 1;
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const header = root.querySelector('header.page-header');
    const createBtn = header?.querySelector('button.btn-primary');
    const kpiGrid = root.querySelector('.kpi-grid');
    const filters = root.querySelector('.filters-card');
    const listGrid = root.querySelector('.besoins-grid');
    const pagination = root.querySelector('.pagination-bar');

    expect(header?.textContent).toContain('Mes dons');
    expect(createBtn?.textContent?.trim()).toBe('+ Proposer un don');
    expect(kpiGrid?.querySelectorAll('.kpi-card').length).toBe(4);
    expect(filters).not.toBeNull();
    expect(listGrid).not.toBeNull();
    expect(pagination).not.toBeNull();

    // Vérifie l'ordre exact dans le DOM : header < KPI < filtres < liste < pagination
    expect(header!.compareDocumentPosition(kpiGrid!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(kpiGrid!.compareDocumentPosition(filters!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(filters!.compareDocumentPosition(listGrid!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
    expect(listGrid!.compareDocumentPosition(pagination!) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('ouvre et ferme la modale via le bouton +, le bouton ×, le clic extérieur et Échap', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.modal-backdrop')).toBeNull();

    const openBtn = root.querySelector('header.page-header button.btn-primary') as HTMLButtonElement;
    openBtn.click();
    fixture.detectChanges();
    expect(root.querySelector('[role="dialog"]')).not.toBeNull();

    // Clic à l'intérieur du panneau : reste ouverte
    (root.querySelector('.modal-panel') as HTMLElement).click();
    fixture.detectChanges();
    expect(root.querySelector('[role="dialog"]')).not.toBeNull();

    // Bouton ×
    (root.querySelector('.modal-close') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(root.querySelector('[role="dialog"]')).toBeNull();

    // Clic extérieur sur le backdrop
    openBtn.click();
    fixture.detectChanges();
    (root.querySelector('.modal-backdrop') as HTMLElement).click();
    fixture.detectChanges();
    expect(root.querySelector('[role="dialog"]')).toBeNull();

    // Touche Échap
    openBtn.click();
    fixture.detectChanges();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(root.querySelector('[role="dialog"]')).toBeNull();
  });

  it('filtre dynamiquement les besoins publiés selon la catégorie et réinitialise un choix incompatible', () => {
    const cmp = component as unknown as {
      categories: { set: (v: unknown) => void };
      besoins: { set: (v: unknown) => void };
      besoinsFiltres: () => Array<{ id: string; titre: string }>;
      proposition: { categorieCode: string; besoinCibleId: string | null };
      onCategorieChange: (code: string) => void;
      ouvrirModale: () => void;
    };

    cmp.categories.set([
      { code: 'CAHIERS', libelle: 'Cahiers', uniteReference: 'piece' },
      { code: 'MATERIEL_INFORMATIQUE', libelle: 'Matériel informatique', uniteReference: 'piece' },
      { code: 'STYLOS', libelle: 'Stylos', uniteReference: 'piece' },
    ]);
    cmp.besoins.set([
      { id: 'b-1', titre: 'Lot cahiers', categorieLibelle: 'Cahiers', quantiteDemandee: 20, unite: 'cahiers', statut: 'PUBLIE' },
      { id: 'b-2', titre: 'PC portable', categorieLibelle: 'Materiel informatique', quantiteDemandee: 5, unite: 'piece', statut: 'PUBLIE' },
      { id: 'b-3', titre: 'Brouillon cahiers', categorieLibelle: 'Cahiers', quantiteDemandee: 10, unite: 'cahiers', statut: 'BROUILLON' },
    ]);

    cmp.ouvrirModale();
    cmp.onCategorieChange('CAHIERS');
    expect(cmp.besoinsFiltres().map((b) => b.id)).toEqual(['b-1']);

    cmp.proposition.besoinCibleId = 'b-1';
    cmp.onCategorieChange('MATERIEL_INFORMATIQUE');
    expect(cmp.besoinsFiltres().map((b) => b.id)).toEqual(['b-2']);
    expect(cmp.proposition.besoinCibleId).toBeNull();

    // Catégorie sans besoin : liste vide mais sélecteur toujours présent avec l'option « Don non ciblé »
    cmp.onCategorieChange('STYLOS');
    expect(cmp.besoinsFiltres()).toEqual([]);
    fixture.detectChanges();
    const select = fixture.nativeElement.querySelector('#don-besoin') as HTMLSelectElement | null;
    expect(select).not.toBeNull();
    expect(select?.options.length).toBe(1);
    expect(select?.options[0].textContent).toContain('Don non ciblé');
  });

  it("garde la modale ouverte en cas d'erreur de validation et la ferme après création réussie", () => {
    const cmp = component as unknown as {
      categories: { set: (v: unknown) => void };
      proposition: {
        categorieCode: string;
        quantiteProposee: number;
        unite: string;
        besoinCibleId: string | null;
        etatDescriptif: string;
      };
      onCategorieChange: (code: string) => void;
      ouvrirModale: () => void;
      proposer: () => void;
      modaleOuverte: () => boolean;
      erreurModale: () => string | null;
      succes: () => string | null;
    };

    // Vide les requêtes init pour isoler le POST.
    httpMock.match(() => true);

    cmp.categories.set([{ code: 'CAHIERS', libelle: 'Cahiers', uniteReference: 'cahiers' }]);
    cmp.ouvrirModale();
    cmp.onCategorieChange('CAHIERS');
    cmp.proposition.quantiteProposee = 0;
    cmp.proposer();
    fixture.detectChanges();

    expect(cmp.modaleOuverte()).toBe(true);
    expect(cmp.erreurModale()).toContain('RM-03');
    expect(fixture.nativeElement.querySelector('.modal-panel .alert-error')?.textContent).toContain('RM-03');

    cmp.proposition.quantiteProposee = 15;
    cmp.proposer();

    const postReq = httpMock.expectOne(`${environment.apiUrl}/dons`);
    expect(postReq.request.method).toBe('POST');
    expect(postReq.request.body.categorieCode).toBe('CAHIERS');
    expect(postReq.request.body.unite).toBe('cahiers');
    expect(postReq.request.body.quantiteProposee).toBe(15);
    postReq.flush(createSampleDon({ quantiteProposee: 15 }));

    fixture.detectChanges();
    expect(cmp.modaleOuverte()).toBe(false);
    expect(cmp.erreurModale()).toBeNull();
    expect(cmp.succes()).toContain('Don proposé avec succès');
    expect(cmp.proposition.categorieCode).toBe('');
    expect(cmp.proposition.quantiteProposee).toBe(1);
  });

  it("ouvre une modale d'annulation avec résumé, erreur sous le textarea, fermetures et confirmation RM-07", () => {
    const cmp = component as unknown as {
      categories: { set: (v: unknown) => void };
      besoins: { set: (v: unknown) => void };
      chargement: { set: (v: boolean) => void };
      dons: { set: (v: DonResponse[]) => void };
      donEnAnnulation: () => DonResponse | null;
      motifAnnulation: string;
      succes: () => string | null;
      totalElements: number;
      totalPages: number;
    };

    httpMock.match(() => true);

    const don = createSampleDon({
      id: 'don-annul-1',
      categorieCode: 'CAHIERS',
      quantiteProposee: 12,
      unite: 'cahiers',
      besoinCibleId: 'b-1',
    });
    cmp.categories.set([{ code: 'CAHIERS', libelle: 'Cahiers', uniteReference: 'cahiers' }]);
    cmp.besoins.set([
      { id: 'b-1', titre: 'Lot cahiers', categorieLibelle: 'Cahiers', quantiteDemandee: 20, unite: 'cahiers', statut: 'PUBLIE' },
    ]);
    cmp.chargement.set(false);
    cmp.dons.set([don]);
    cmp.totalElements = 1;
    cmp.totalPages = 1;
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const cancelBtn = root.querySelector('.besoin-card button') as HTMLButtonElement;
    expect(cancelBtn.textContent?.trim()).toBe('Annuler le don');

    cancelBtn.click();
    fixture.detectChanges();

    // Aucun champ texte inline dans la carte : tout se passe dans la modale centrée
    expect(root.querySelector('.besoin-card input')).toBeNull();
    const modal = root.querySelector('.modal-annulation [role="dialog"]') as HTMLElement | null;
    expect(modal).not.toBeNull();
    expect(modal?.textContent).toContain('Cahiers');
    expect(modal?.textContent).toContain('12 cahiers');
    expect(modal?.textContent).toContain('Lot cahiers');

    // Validation avec motif vide : erreur directement sous le textarea, pas en haut de page
    const submitBtn = modal!.querySelector('button[type="submit"]') as HTMLButtonElement;
    expect(submitBtn.classList.contains('btn-danger')).toBe(true);
    submitBtn.click();
    fixture.detectChanges();

    expect(cmp.donEnAnnulation()?.id).toBe('don-annul-1');
    const textarea = modal!.querySelector('textarea#don-motif-annulation') as HTMLTextAreaElement;
    const fieldError = textarea.parentElement?.querySelector('#don-motif-erreur.field-error');
    expect(fieldError?.textContent?.trim()).toBe("Le motif d'annulation est obligatoire.");
    expect(root.querySelector('section > .alert-error')).toBeNull();

    // Clic intérieur : reste ouverte ; clic extérieur : ferme
    (modal as HTMLElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-annulation')).not.toBeNull();
    (root.querySelector('.modal-annulation') as HTMLElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-annulation')).toBeNull();

    // Fermeture via Échap
    cancelBtn.click();
    fixture.detectChanges();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(root.querySelector('.modal-annulation')).toBeNull();

    // Fermeture via Retour
    cancelBtn.click();
    fixture.detectChanges();
    (root.querySelector('.modal-annulation .btn-secondary') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-annulation')).toBeNull();

    // Confirmation valide : POST /dons/{id}/annulation, fermeture + rafraîchissement
    cancelBtn.click();
    fixture.detectChanges();
    cmp.motifAnnulation = 'Changement de disponibilité';
    (root.querySelector('.modal-annulation button[type="submit"]') as HTMLButtonElement).click();

    const postReq = httpMock.expectOne(`${environment.apiUrl}/dons/don-annul-1/annulation`);
    expect(postReq.request.method).toBe('POST');
    expect(postReq.request.body).toEqual({ motif: 'Changement de disponibilité' });
    postReq.flush(createSampleDon({ id: 'don-annul-1', statut: 'ANNULE' }));

    const refreshReqs = httpMock.match((req) => req.url === `${environment.apiUrl}/dons/mes-dons`);
    expect(refreshReqs.length).toBeGreaterThanOrEqual(1);
    fixture.detectChanges();

    expect(cmp.donEnAnnulation()).toBeNull();
    expect(root.querySelector('.modal-annulation')).toBeNull();
    expect(cmp.succes()).toBe('Don annulé.');
  });
});
