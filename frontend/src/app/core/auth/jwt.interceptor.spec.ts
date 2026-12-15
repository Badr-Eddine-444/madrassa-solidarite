import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';
import { jwtInterceptor } from './jwt.interceptor';

function createFakeJwt(expSecondsFromNow = 3600): string {
  const header = btoa(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = btoa(
    JSON.stringify({
      sub: '11111111-1111-1111-1111-111111111111',
      email: 'test@madrassa.ma',
      roles: ['DONATEUR'],
      structureId: null,
      exp: Math.floor(Date.now() / 1000) + expSecondsFromNow,
    })
  );
  return `${header}.${payload}.signature`;
}

describe('jwtInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let router: Router;
  let authService: AuthService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([jwtInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    authService = TestBed.inject(AuthService);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('ajoute le header Authorization Bearer sur les appels vers environment.apiUrl', () => {
    const token = createFakeJwt();
    localStorage.setItem('madrassa_jwt_token', token);
    vi.spyOn(authService, 'getToken').mockReturnValue(token);

    http.get(`${environment.apiUrl}/utilisateurs/moi`).subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/utilisateurs/moi`);
    expect(req.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    req.flush({});
  });

  it('n’ajoute pas le header Authorization sur une URL externe', () => {
    const token = createFakeJwt();
    vi.spyOn(authService, 'getToken').mockReturnValue(token);

    http.get('https://example.org/public').subscribe();

    const req = httpMock.expectOne('https://example.org/public');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('déconnecte et redirige vers /connexion sur une réponse 401', () => {
    const token = createFakeJwt();
    vi.spyOn(authService, 'getToken').mockReturnValue(token);
    const logoutSpy = vi.spyOn(authService, 'deconnexion');
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    http.get(`${environment.apiUrl}/utilisateurs/moi`).subscribe({
      error: () => undefined,
    });

    const req = httpMock.expectOne(`${environment.apiUrl}/utilisateurs/moi`);
    req.flush({ status: 401, error: 'Unauthorized', message: 'Expiré', path: '/api/v1/utilisateurs/moi' }, {
      status: 401,
      statusText: 'Unauthorized',
    });

    expect(logoutSpy).toHaveBeenCalledTimes(1);
    expect(navigateSpy).toHaveBeenCalledWith(['/connexion']);
  });
});
