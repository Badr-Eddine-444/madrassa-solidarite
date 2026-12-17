import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { AffectationsService } from './affectations.service';

describe('AffectationsService', () => {
  let service: AffectationsService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AffectationsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('aDecider envoie GET /api/v1/affectations/a-decider', () => {
    service.aDecider().subscribe((page) => expect(page.contenu.length).toBe(0));

    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/affectations/a-decider`);
    expect(req.request.method).toBe('GET');
    req.flush({ contenu: [], page: 0, taille: 20, totalElements: 0, totalPages: 0 });
  });

  it('decider envoie POST /decision (partiel)', () => {
    service.decider('a1', { decision: 'PARTIELLEMENT_ACCEPTEE', quantiteAcceptee: 12 }).subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/affectations/a1/decision`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.decision).toBe('PARTIELLEMENT_ACCEPTEE');
    expect(req.request.body.quantiteAcceptee).toBe(12);
    req.flush({});
  });
});
