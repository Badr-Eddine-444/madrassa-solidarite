import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { CoordinateurService } from './coordinateur.service';

describe('CoordinateurService', () => {
  let service: CoordinateurService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(CoordinateurService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('donsNonCibles envoie GET /api/v1/dons/non-cibles', () => {
    service.donsNonCibles().subscribe();
    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/dons/non-cibles`);
    expect(req.request.method).toBe('GET');
    req.flush({ contenu: [], page: 0, taille: 20, totalElements: 0, totalPages: 0 });
  });

  it('creerOperation envoie POST /api/v1/operations', () => {
    service.creerOperation({ datePrevue: '2026-12-20', notes: null }).subscribe();
    const req = httpMock.expectOne(`${environment.apiUrl}/operations`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.datePrevue).toBe('2026-12-20');
    req.flush({});
  });

  it('changerStatut envoie PUT /statut avec le statut cible', () => {
    service.changerStatut('op1', 'EN_COURS').subscribe();
    const req = httpMock.expectOne(`${environment.apiUrl}/operations/op1/statut`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.body.statut).toBe('EN_COURS');
    req.flush({});
  });
});
