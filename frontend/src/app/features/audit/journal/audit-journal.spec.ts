import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../../environments/environment';
import { routes } from '../../../app.routes';
import { EvenementAuditResponse } from '../audit.service';
import { AuditJournal } from './audit-journal';

describe('AuditJournal', () => {
  let component: AuditJournal;
  let fixture: ComponentFixture<AuditJournal>;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AuditJournal],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AuditJournal);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  afterEach(() => {
    httpMock.match(() => true);
  });

  function flushEvents(evenements: EvenementAuditResponse[]): void {
    const req = httpMock.expectOne((r) => r.url === `${environment.apiUrl}/audit/evenements`);
    req.flush({
      contenu: evenements,
      page: 0,
      taille: 20,
      totalElements: evenements.length,
      totalPages: 1,
    });
    fixture.detectChanges();
  }

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('formate la date, le service, les badges action, cible, acteur et les détails cle=valeur', () => {
    const cibleUuid = '12345678-aaaa-bbbb-cccc-1234567890ab';
    const acteurUuid = 'abcdef12-3456-7890-abcd-ef1234567890';
    const donUuid = '99887766-5544-3322-1100-aabbccddeeff';

    flushEvents([
      {
        id: 'evt-1',
        sourceService: 'service-dons-distribution',
        acteurId: acteurUuid,
        action: 'RECEPTION_CONFIRMEE',
        cibleType: 'AFFECTATION',
        cibleId: cibleUuid,
        details: `donId=${donUuid},quantite=15,categorie=CAHIERS`,
        horodatage: '2026-12-19T18:23:31Z',
      },
      {
        id: 'evt-2',
        sourceService: 'service-besoins',
        acteurId: null,
        action: 'BESOIN_ANNULE',
        cibleType: 'BESOIN',
        cibleId: cibleUuid,
        details: 'Motif libre sans format clé valeur',
        horodatage: '2026-12-19T19:00:00Z',
      },
      {
        id: 'evt-3',
        sourceService: 'service-dons-distribution',
        acteurId: acteurUuid,
        action: 'DON_PROPOSE',
        cibleType: 'DON',
        cibleId: cibleUuid,
        details: null,
        horodatage: '2026-12-19T19:10:00Z',
      },
    ]);

    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.page-header')?.textContent).not.toContain('RM-12');
    expect(root.querySelector('.page-header')?.textContent).not.toContain('append-only');
    expect(root.querySelector('.audit-table-wrapper')).not.toBeNull();

    const rows = root.querySelectorAll('tbody tr');
    expect(rows.length).toBe(3);

    // Ligne 1 : horodatage lisible, service court, badge vert, cible 2 lignes, acteur court, details en badges
    const row1 = rows[0];
    expect(row1.querySelector('.col-horodatage')?.textContent?.trim()).toMatch(
      /^\d{2}\/\d{2}\/\d{4} \d{2}:\d{2}:\d{2}$/,
    );
    const serviceTag = row1.querySelector('.service-tag') as HTMLElement;
    expect(serviceTag.textContent?.trim()).toBe('dons-distribution');
    expect(serviceTag.getAttribute('title')).toBe('service-dons-distribution');

    const action1 = row1.querySelector('.action-badge') as HTMLElement;
    expect(action1.classList.contains('badge-success')).toBe(true);

    expect(row1.querySelector('.cible-type')?.textContent?.trim()).toBe('AFFECTATION');
    const cibleIdSpan = row1.querySelector('.col-cible .mono-id') as HTMLElement;
    expect(cibleIdSpan.textContent?.trim()).toBe('12345678…');
    expect(cibleIdSpan.getAttribute('title')).toBe(cibleUuid);

    const acteurSpan = row1.querySelector('.col-acteur .mono-id') as HTMLElement;
    expect(acteurSpan.textContent?.trim()).toBe('abcdef12…');
    expect(acteurSpan.getAttribute('title')).toBe(acteurUuid);

    const chips = Array.from(row1.querySelectorAll('.detail-chip')) as HTMLElement[];
    expect(chips.length).toBe(3);
    expect(chips[0].textContent?.replace(/\s+/g, '')).toBe('donId=99887766…');
    expect(chips[0].getAttribute('title')).toBe(donUuid);
    expect(chips[1].textContent?.replace(/\s+/g, '')).toBe('quantite=15');
    expect(chips[2].textContent?.replace(/\s+/g, '')).toBe('categorie=CAHIERS');

    // Ligne 2 : badge rouge, acteur système, texte libre
    const row2 = rows[1];
    expect(row2.querySelector('.action-badge')?.classList.contains('badge-danger')).toBe(true);
    expect(row2.querySelector('.col-acteur')?.textContent?.trim()).toBe('système');
    expect(row2.querySelector('.details-texte')?.textContent?.trim()).toBe(
      'Motif libre sans format clé valeur',
    );

    // Ligne 3 : badge bleu, détails vide
    const row3 = rows[2];
    expect(row3.querySelector('.action-badge')?.classList.contains('badge-info')).toBe(true);
    expect(row3.querySelector('.details-vide')?.textContent?.trim()).toBe('—');
  });
});
