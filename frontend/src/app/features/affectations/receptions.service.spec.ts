import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { ReceptionsService } from './receptions.service';

describe('ReceptionsService', () => {
  let service: ReceptionsService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ReceptionsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it("confirmerReception envoie POST /receptions (RM-08)", () => {
    service
      .confirmerReception('a1', {
        quantiteRecue: 12,
        dateReception: '2026-12-15',
        conforme: true,
        commentaireEcart: null,
      })
      .subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/affectations/a1/receptions`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.quantiteRecue).toBe(12);
    req.flush({});
  });

  it("historique envoie GET /receptions pagine", () => {
    service.historique('a1').subscribe();
    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/affectations/a1/receptions`);
    expect(req.request.method).toBe('GET');
    req.flush({ contenu: [], page: 0, taille: 20, totalElements: 0, totalPages: 0 });
  });
});
