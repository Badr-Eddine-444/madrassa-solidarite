import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting, HttpTestingController } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { DonsService, DonResponse, PageResponse } from './dons.service';

const pageVide: PageResponse<DonResponse> = {
  contenu: [],
  page: 0,
  taille: 20,
  totalElements: 0,
  totalPages: 0,
};

describe('DonsService', () => {
  let service: DonsService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(DonsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('proposerDon envoie POST /api/v1/dons', () => {
    const don: DonResponse = {
      id: 'd1',
      donateurId: 'u1',
      besoinCibleId: null,
      categorieCode: 'CAHIERS',
      quantiteProposee: 10,
      quantiteAcceptee: 0,
      quantiteAffectee: 0,
      quantiteRecue: 0,
      soldeDisponible: 10,
      unite: 'piece',
      etatDescriptif: null,
      statut: 'PROPOSE',
      dateCreation: '2026-12-15T00:00:00Z',
      dateAnnulation: null,
      motifAnnulation: null,
    };
    service
      .proposerDon({ categorieCode: 'CAHIERS', quantiteProposee: 10, unite: 'piece' })
      .subscribe((reponse) => expect(reponse.id).toBe('d1'));

    const req = httpMock.expectOne(`${environment.apiUrl}/dons`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.categorieCode).toBe('CAHIERS');
    req.flush(don);
  });

  it('mesDons envoie GET avec pagination et filtre statut', () => {
    service.mesDons('PROPOSE', 0, 5).subscribe((page) => expect(page.totalElements).toBe(0));

    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/dons/mes-dons`);
    expect(req.request.method).toBe('GET');
    expect(req.request.params.get('statut')).toBe('PROPOSE');
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('taille')).toBe('5');
    req.flush(pageVide);
  });

  it("annulerDon envoie POST /annulation avec le motif", () => {
    service.annulerDon('d1', 'motif').subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/dons/d1/annulation`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.motif).toBe('motif');
    req.flush({});
  });
});
