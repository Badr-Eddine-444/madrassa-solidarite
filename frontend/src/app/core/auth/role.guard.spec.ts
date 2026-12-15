import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { AuthService } from './auth.service';
import { roleGuard } from './role.guard';

describe('roleGuard', () => {
  let router: Router;
  let authService: AuthService;

  const makeRoute = (roles?: string[]): ActivatedRouteSnapshot =>
    ({ data: roles ? { roles } : {} }) as unknown as ActivatedRouteSnapshot;

  const makeState = (url: string): RouterStateSnapshot =>
    ({ url }) as unknown as RouterStateSnapshot;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient()],
    });
    router = TestBed.inject(Router);
    authService = TestBed.inject(AuthService);
  });

  it('autorise l’accès lorsque le rôle requis est présent', () => {
    vi.spyOn(authService, 'isAuthenticated').mockReturnValue(true);
    vi.spyOn(authService, 'hasAnyRole').mockReturnValue(true);

    const result = TestBed.runInInjectionContext(() =>
      roleGuard(makeRoute(['ADMIN']), makeState('/admin/structures'))
    );

    expect(result).toBe(true);
  });

  it('redirige vers /besoins lorsque le rôle requis est absent', () => {
    vi.spyOn(authService, 'isAuthenticated').mockReturnValue(true);
    vi.spyOn(authService, 'hasAnyRole').mockReturnValue(false);

    const result = TestBed.runInInjectionContext(() =>
      roleGuard(makeRoute(['ADMIN']), makeState('/admin/structures'))
    );

    expect(result instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(result as UrlTree)).toBe('/besoins');
  });

  it('redirige vers /connexion lorsque l’utilisateur n’est pas authentifié', () => {
    vi.spyOn(authService, 'isAuthenticated').mockReturnValue(false);

    const result = TestBed.runInInjectionContext(() =>
      roleGuard(makeRoute(['REPRESENTANT']), makeState('/mes-besoins'))
    );

    expect(result instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(result as UrlTree)).toBe('/connexion?redirect=%2Fmes-besoins');
  });
});
