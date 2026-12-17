import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../../../app.routes';

import { DonList, messageErreurApi } from './don-list';

describe('DonList', () => {
  let component: DonList;
  let fixture: ComponentFixture<DonList>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DonList],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    fixture = TestBed.createComponent(DonList);
    component = fixture.componentInstance;
    fixture.detectChanges();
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
});
