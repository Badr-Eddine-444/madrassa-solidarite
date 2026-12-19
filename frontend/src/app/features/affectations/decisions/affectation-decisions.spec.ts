import { signal } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../../environments/environment';
import { routes } from '../../../app.routes';
import { AuthService } from '../../../core/auth/auth.service';
import { RoleCode, Utilisateur } from '../../../core/models/auth.models';
import { Besoin } from '../../besoins/besoin.models';
import { AffectationResponse } from '../affectations.service';
import { AffectationDecisions } from './affectation-decisions';

function createAuthStub(user: Utilisateur | null = {
  id: 'rep-1',
  nom: 'Représentant Test',
  email: 'rep@madrassa.ma',
  statut: 'ACTIF',
  structureId: 'struct-1',
  roles: ['REPRESENTANT'],
  dateCreation: '2026-12-01T10:00:00Z',
}) {
  const currentUser = signal<Utilisateur | null>(user);
  return {
    currentUser: currentUser.asReadonly(),
    hasAnyRole(roles: RoleCode[]): boolean {
      const u = currentUser();
      return !!u && roles.some((r) => u.roles.includes(r));
    },
  };
}

function createSampleAffectation(overrides: Partial<AffectationResponse> = {}): AffectationResponse {
  return {
    id: 'aff-1',
    donId: 'don-1',
    besoinId: '12345678-aaaa-bbbb-cccc-1234567890ab',
    structureId: 'struct-1',
    operationId: null,
    quantiteAffectee: 20,
    quantiteAcceptee: null,
    decision: 'EN_ATTENTE',
    motifDecision: null,
    dateDecision: null,
    decidePar: null,
    statut: 'PROPOSEE',
    dateCreation: '2026-12-10T10:00:00Z',
    dateModification: '2026-12-10T10:00:00Z',
    ...overrides,
  };
}

function createSampleBesoin(overrides: Partial<Besoin> = {}): Besoin {
  return {
    id: '12345678-aaaa-bbbb-cccc-1234567890ab',
    structureId: 'struct-1',
    categorieId: 1,
    categorieLibelle: 'Cahiers',
    titre: 'Lot de 50 cahiers 96 pages',
    description: null,
    quantiteDemandee: 50,
    unite: 'cahiers',
    priorite: 'HAUTE',
    region: 'Rabat-Salé-Kénitra',
    ville: 'Rabat',
    echeance: null,
    statut: 'PUBLIE',
    version: 0,
    dateCreation: '2026-12-09T10:00:00Z',
    quantiteCouverte: 0,
    etatCouverture: 'NON_COUVERT',
    ...overrides,
  };
}

describe('AffectationDecisions', () => {
  let component: AffectationDecisions;
  let fixture: ComponentFixture<AffectationDecisions>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AffectationDecisions],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(routes),
        { provide: AuthService, useValue: createAuthStub() },
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AffectationDecisions);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.match(() => true);
  });

  function flushInitialData(
    affectations: AffectationResponse[] = [createSampleAffectation()],
    besoins: Besoin[] = [createSampleBesoin()],
  ): void {
    const besoinReq = httpMock.expectOne(`${environment.apiUrl}/besoins/mes-besoins`);
    besoinReq.flush(besoins);

    const affReq = httpMock.expectOne((req) => req.url === `${environment.apiUrl}/affectations/a-decider`);
    affReq.flush({
      contenu: affectations,
      page: 0,
      taille: 20,
      totalElements: affectations.length,
      totalPages: 1,
    });
    fixture.detectChanges();
  }

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('affiche les cartes horizontales avec titre, catégorie, unité et les 3 boutons sans champ inline', () => {
    flushInitialData([
      createSampleAffectation(),
      createSampleAffectation({ id: 'aff-2', besoinId: 'abcdef12-0000-0000-0000-000000000000', quantiteAffectee: 5 }),
    ]);

    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('table')).toBeNull();

    const cards = root.querySelectorAll('.affectation-card');
    expect(cards.length).toBe(2);

    const firstCard = cards[0];
    expect(firstCard.querySelector('input')).toBeNull();
    expect(firstCard.querySelector('textarea')).toBeNull();
    expect(firstCard.textContent).toContain('Cahiers');
    expect(firstCard.textContent).toContain('En attente de décision');
    expect(firstCard.textContent).toContain('Lot de 50 cahiers 96 pages');
    expect(firstCard.textContent).toContain('20');
    expect(firstCard.textContent).toContain('cahiers');

    const buttons = Array.from(firstCard.querySelectorAll('button')).map((b) => b.textContent?.trim());
    expect(buttons).toEqual(['Accepter', 'Accepter partiellement', 'Refuser']);

    // Fallback ID court si le besoin est introuvable
    expect(cards[1].textContent).toContain('Besoin #abcdef12');
  });

  it("gère l'acceptation totale directe via POST /decision", () => {
    flushInitialData();

    const root = fixture.nativeElement as HTMLElement;
    const acceptBtn = root.querySelector('.affectation-card button.btn-primary') as HTMLButtonElement;
    acceptBtn.click();

    const req = httpMock.expectOne(`${environment.apiUrl}/affectations/aff-1/decision`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({ decision: 'ACCEPTEE' });
    req.flush(createSampleAffectation({ decision: 'ACCEPTEE' }));

    // Rafraîchissement déclenché après succès
    const refreshReq = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/affectations/a-decider`);
    refreshReq.flush({ contenu: [], page: 0, taille: 20, totalElements: 0, totalPages: 0 });
    fixture.detectChanges();

    expect(root.textContent).toContain('Décision enregistrée.');
  });

  it("ouvre la modale d'acceptation partielle, valide les bornes sous le champ et confirme", () => {
    flushInitialData();

    const root = fixture.nativeElement as HTMLElement;
    const partialBtn = root.querySelector('.affectation-card button.btn-secondary') as HTMLButtonElement;
    partialBtn.click();
    fixture.detectChanges();

    const modal = root.querySelector('.modal-partielle [role="dialog"]') as HTMLElement;
    expect(modal).not.toBeNull();
    expect(modal.textContent).toContain('20 cahiers');

    // Valeur invalide (0) -> erreur directement sous l'input
    const input = modal.querySelector('#quantite-partielle-input') as HTMLInputElement;
    const cmp = component as unknown as { onQuantitePartielleChange: (v: number | null) => void };
    cmp.onQuantitePartielleChange(20);
    (modal.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const err = input.parentElement?.querySelector('#quantite-partielle-erreur.field-error');
    expect(err?.textContent).toContain('1 et 19');
    expect(root.querySelector('section > .alert-error')).toBeNull();

    // Fermeture via clic extérieur et Échap ; clic intérieur garde la modale ouverte
    modal.click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-partielle')).not.toBeNull();
    (root.querySelector('.modal-partielle') as HTMLElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-partielle')).toBeNull();

    partialBtn.click();
    fixture.detectChanges();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(root.querySelector('.modal-partielle')).toBeNull();

    // Fermeture via ×
    partialBtn.click();
    fixture.detectChanges();
    (root.querySelector('.modal-partielle .modal-close') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-partielle')).toBeNull();

    // Soumission valide
    partialBtn.click();
    fixture.detectChanges();
    cmp.onQuantitePartielleChange(8);
    (root.querySelector('.modal-partielle button[type="submit"]') as HTMLButtonElement).click();

    const req = httpMock.expectOne(`${environment.apiUrl}/affectations/aff-1/decision`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      decision: 'PARTIELLEMENT_ACCEPTEE',
      quantiteAcceptee: 8,
    });
    req.flush(createSampleAffectation({ decision: 'PARTIELLEMENT_ACCEPTEE', quantiteAcceptee: 8 }));
    fixture.detectChanges();

    expect(root.querySelector('.modal-partielle')).toBeNull();
  });

  it('ouvre la modale de refus RM-04, affiche erreur sous le textarea si vide et confirme', () => {
    flushInitialData();

    const root = fixture.nativeElement as HTMLElement;
    const refuseBtn = root.querySelector('.affectation-card button.btn-danger') as HTMLButtonElement;
    refuseBtn.click();
    fixture.detectChanges();

    const modal = root.querySelector('.modal-refus [role="dialog"]') as HTMLElement;
    expect(modal).not.toBeNull();
    expect(modal.textContent).toContain('Lot de 50 cahiers 96 pages');
    expect(modal.textContent).toContain('20 cahiers');

    // Motif vide -> erreur directement sous le textarea
    const textarea = modal.querySelector('#motif-refus-input') as HTMLTextAreaElement;
    (modal.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const err = textarea.parentElement?.querySelector('#motif-refus-erreur.field-error');
    expect(err?.textContent?.trim()).toBe('Le motif du refus est obligatoire.');
    expect(root.querySelector('section > .alert-error')).toBeNull();

    // Fermeture via Annuler
    (modal.querySelector('button.btn-secondary') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.modal-refus')).toBeNull();

    // Confirmation avec motif valide
    refuseBtn.click();
    fixture.detectChanges();
    const cmp = component as unknown as { onMotifRefusChange: (v: string) => void };
    cmp.onMotifRefusChange('Besoin déjà couvert');
    (root.querySelector('.modal-refus button[type="submit"]') as HTMLButtonElement).click();

    const req = httpMock.expectOne(`${environment.apiUrl}/affectations/aff-1/decision`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      decision: 'REFUSEE',
      motif: 'Besoin déjà couvert',
    });
    req.flush(createSampleAffectation({ decision: 'REFUSEE', motifDecision: 'Besoin déjà couvert' }));
    fixture.detectChanges();

    expect(root.querySelector('.modal-refus')).toBeNull();
  });
});
