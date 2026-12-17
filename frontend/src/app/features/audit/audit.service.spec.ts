import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { AuditService } from './audit.service';

describe('AuditService', () => {
  let service: AuditService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuditService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('consulterJournal envoie GET /api/v1/evenements avec filtres', () => {
    service
      .consulterJournal({ action: 'RECEPTION_CONFIRMEE', cibleType: 'AFFECTATION' })
      .subscribe();
    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/audit/evenements`);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('action')).toBe('RECEPTION_CONFIRMEE');
    expect(req.request.params.get('cibleType')).toBe('AFFECTATION');
    req.flush({ contenu: [], page: 0, taille: 20, totalElements: 0, totalPages: 0 });
  });

  it('consulterIndicateurs envoie GET /api/v1/indicateurs (public)', () => {
    service.consulterIndicateurs('QUANTITES_RECUES').subscribe();
    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/audit/indicateurs`);
    expect(req.request.params.get('cle')).toBe('QUANTITES_RECUES');
    req.flush([]);
  });
});
