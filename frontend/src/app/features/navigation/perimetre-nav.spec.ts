import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { routes } from '../../app.routes';

import { AuthService } from '../../core/auth/auth.service';
import { PerimetreNav } from './perimetre-nav';

/**
 * Navigation isolée filtrée par rôle (harmonisation 2026-12-15).
 * L'authentification est simulée via AuthService.connexion() (le JWT réel
 * est posé par l'émetteur 8081 ; ici le token factice suffit au décodage
 * des claims côté client).
 */
function fauxJwt(roles: string[]): string {
  const b64 = (o: object) =>
    btoa(JSON.stringify(o)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  const claims = {
    sub: '11111111-1111-1111-1111-111111111111',
    email: 'test@madrassa.ma',
    roles,
    structureId: '22222222-2222-2222-2222-222222222222',
    exp: Math.floor(Date.now() / 1000) + 3600,
  };
  return `x.${b64(claims)}.y`;
}

describe('PerimetreNav', () => {
  let fixture: ComponentFixture<PerimetreNav>;
  let authService: AuthService;

  beforeEach(async () => {
    localStorage.removeItem('madrassa_jwt_token');
    await TestBed.configureTestingModule({
      imports: [PerimetreNav],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter(routes),
      ],
    }).compileComponents();

    authService = TestBed.inject(AuthService);
    fixture = TestBed.createComponent(PerimetreNav);
  });

  afterEach(() => {
    authService.deconnexion();
  });

  function hrefsVisibles(): (string | null)[] {
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    return [...compiled.querySelectorAll('a')].map((a) => a.getAttribute('href'));
  }

  function connecter(roles: string[]): void {
    const token = fauxJwt(roles);
    authService['persistAuth']({
      token,
      utilisateur: {
        id: '11111111-1111-1111-1111-111111111111',
        nom: 'Test',
        email: 'test@madrassa.ma',
        statut: 'ACTIF',
        structureId: '22222222-2222-2222-2222-222222222222',
        roles: roles as never[],
        dateCreation: '',
      },
    });
  }

  it('non authentifié : aucun lien du périmètre n\'est visible', () => {
    expect(hrefsVisibles()).toEqual([]);
  });

  it('REPRESENTANT : voit Décider et Réceptions, pas Coordinateur ni Audit', () => {
    connecter(['REPRESENTANT']);
    const hrefs = hrefsVisibles();
    expect(hrefs).toContain('/affectations/decider');
    expect(hrefs).toContain('/affectations/receptions');
    expect(hrefs).toContain('/indicateurs');
    expect(hrefs).not.toContain('/affectations/coordinateur');
    expect(hrefs).not.toContain('/audit');
  });

  it('ADMIN : voit tous les modules du périmètre', () => {
    connecter(['ADMIN']);
    const hrefs = hrefsVisibles();
    expect(hrefs).toEqual(
      expect.arrayContaining([
        '/dons',
        '/affectations/decider',
        '/affectations/coordinateur',
        '/affectations/receptions',
        '/audit',
        '/indicateurs',
      ]),
    );
  });
});
