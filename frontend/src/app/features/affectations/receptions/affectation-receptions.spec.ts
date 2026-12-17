import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../../../app.routes';

import { AffectationReceptions } from './affectation-receptions';

describe('AffectationReceptions', () => {
  let component: AffectationReceptions;
  let fixture: ComponentFixture<AffectationReceptions>;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AffectationReceptions],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AffectationReceptions);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('préremplit la saisie à 1 (jamais le total accepté — risque de dépassement 409)', () => {
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const cmp = component as any;
    const affectation = {
      id: 'a1', donId: 'd', besoinId: 'b', structureId: 's', operationId: null,
      quantiteAffectee: 10, quantiteAcceptee: 10, decision: 'ACCEPTEE' as const,
      motifDecision: null, dateDecision: null, decidePar: null, statut: 'ACCEPTEE',
      dateCreation: '', dateModification: '',
    };
    cmp.preparerSaisie(affectation);
    expect(cmp.saisies.get('a1')?.quantite).toBe(1);
  });

  it('refuse une quantité non entière et bloque la double soumission', () => {
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const cmp = component as any;
    const affectation = {
      id: 'a2', donId: 'd', besoinId: 'b', structureId: 's', operationId: null,
      quantiteAffectee: 10, quantiteAcceptee: 10, decision: 'ACCEPTEE' as const,
      motifDecision: null, dateDecision: null, decidePar: null, statut: 'ACCEPTEE',
      dateCreation: '', dateModification: '',
    };
    cmp.preparerSaisie(affectation);
    cmp.saisies.get('a2')!.quantite = 2.5;
    cmp.confirmer(affectation);
    expect(cmp.erreur()).toContain('entier');
  });
});
