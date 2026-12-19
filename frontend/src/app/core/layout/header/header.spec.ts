import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthService } from '../../auth/auth.service';
import { RoleCode } from '../../models/auth.models';
import { Header } from './header';

@Component({ template: '' })
class DummyPage {}

function createAuthStub() {
  const isAuthenticated = signal(false);
  const roles = signal<RoleCode[]>([]);

  return {
    isAuthenticated: isAuthenticated.asReadonly(),
    setSession(authenticated: boolean, nextRoles: RoleCode[] = []): void {
      isAuthenticated.set(authenticated);
      roles.set(nextRoles);
    },
    hasRole(role: RoleCode): boolean {
      return isAuthenticated() && roles().includes(role);
    },
    hasAnyRole(expected: RoleCode[]): boolean {
      return isAuthenticated() && expected.some((role) => roles().includes(role));
    },
    deconnexion(): void {
      isAuthenticated.set(false);
      roles.set([]);
    },
  };
}

function getNavLinks(fixture: ComponentFixture<Header>): Array<{ text: string; href: string | null }> {
  const nav = fixture.nativeElement.querySelector('nav.main-nav') as HTMLElement;
  return Array.from(nav.querySelectorAll('a')).map((anchor) => ({
    text: anchor.textContent?.trim() ?? '',
    href: anchor.getAttribute('href'),
  }));
}

function getDropdownButtons(fixture: ComponentFixture<Header>): HTMLButtonElement[] {
  const nav = fixture.nativeElement.querySelector('nav.main-nav') as HTMLElement;
  return Array.from(nav.querySelectorAll('button.nav-dropdown-trigger'));
}

function clickDropdown(fixture: ComponentFixture<Header>, label: string): HTMLButtonElement {
  const button = getDropdownButtons(fixture).find((btn) => btn.textContent?.includes(label));
  if (!button) {
    throw new Error(`Bouton de menu déroulant introuvable : ${label}`);
  }
  button.click();
  fixture.detectChanges();
  return button;
}

describe('Header', () => {
  let authStub: ReturnType<typeof createAuthStub>;
  let fixture: ComponentFixture<Header>;
  let router: Router;

  beforeEach(async () => {
    authStub = createAuthStub();

    await TestBed.configureTestingModule({
      imports: [Header],
      providers: [
        provideRouter([{ path: '**', component: DummyPage }]),
        { provide: AuthService, useValue: authStub },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
    fixture = TestBed.createComponent(Header);
    fixture.detectChanges();
  });

  it('affiche les liens publics pour un visiteur non connecté', () => {
    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Connexion', href: '/connexion' },
      { text: 'Inscription', href: '/inscription' },
    ]);
    expect(getDropdownButtons(fixture)).toHaveLength(0);
    expect(fixture.nativeElement.textContent).not.toContain('Ma structure');
    expect(fixture.nativeElement.textContent).not.toContain('Déconnexion');
  });

  it('affiche les liens DONATEUR sans Ma structure', () => {
    authStub.setSession(true, ['DONATEUR']);
    fixture.detectChanges();

    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Mes dons', href: '/dons' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);
    expect(getDropdownButtons(fixture)).toHaveLength(0);
    expect(fixture.nativeElement.textContent).not.toContain('Ma structure');
    expect(fixture.nativeElement.textContent).toContain('Déconnexion');
  });

  it('affiche les liens COORDINATEUR sans Ma structure', () => {
    authStub.setSession(true, ['COORDINATEUR']);
    fixture.detectChanges();

    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Distribution', href: '/affectations/coordinateur' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);
    expect(getDropdownButtons(fixture)).toHaveLength(0);
    expect(fixture.nativeElement.textContent).not.toContain('Ma structure');
    expect(fixture.nativeElement.textContent).toContain('Déconnexion');
  });

  it('affiche les menus déroulants Structure et Réceptions pour un REPRESENTANT', () => {
    authStub.setSession(true, ['REPRESENTANT']);
    fixture.detectChanges();

    expect(getDropdownButtons(fixture).map((b) => b.textContent?.replace('▾', '').trim())).toEqual([
      'Structure',
      'Réceptions',
    ]);

    const structureBtn = clickDropdown(fixture, 'Structure');
    expect(structureBtn.getAttribute('aria-expanded')).toBe('true');
    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Ma structure', href: '/ma-structure' },
      { text: 'Mes besoins', href: '/mes-besoins' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);

    const receptionsBtn = clickDropdown(fixture, 'Réceptions');
    expect(structureBtn.getAttribute('aria-expanded')).toBe('false');
    expect(receptionsBtn.getAttribute('aria-expanded')).toBe('true');
    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Décider', href: '/affectations/decider' },
      { text: 'Réceptions', href: '/affectations/receptions' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);
  });

  it('affiche uniquement Administration pour un ADMIN sans menu Opérations', () => {
    authStub.setSession(true, ['ADMIN', 'DONATEUR', 'COORDINATEUR', 'REPRESENTANT']);
    fixture.detectChanges();

    expect(getDropdownButtons(fixture).map((b) => b.textContent?.replace('▾', '').trim())).toEqual([
      'Administration',
    ]);
    expect(fixture.nativeElement.textContent).not.toContain('Opérations');
    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);
    expect(fixture.nativeElement.textContent).toContain('Déconnexion');

    clickDropdown(fixture, 'Administration');
    const links = getNavLinks(fixture);
    expect(links).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Structures', href: '/admin/structures' },
      { text: 'Utilisateurs', href: '/admin/utilisateurs' },
      { text: "Journal d'audit", href: '/audit' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);
    expect(fixture.nativeElement.textContent).not.toContain('Mes dons');
    expect(fixture.nativeElement.textContent).not.toContain('Coordinateur');
    expect(fixture.nativeElement.textContent).not.toContain('Décider');
    expect(fixture.nativeElement.textContent).not.toContain('Réceptions');
    expect(fixture.nativeElement.textContent).not.toContain('Ma structure');
    expect(fixture.nativeElement.textContent).not.toContain('Mes besoins');
  });

  it('cumule proprement DONATEUR et COORDINATEUR sans Ma structure', () => {
    authStub.setSession(true, ['DONATEUR', 'COORDINATEUR']);
    fixture.detectChanges();

    expect(getNavLinks(fixture)).toEqual([
      { text: 'Besoins', href: '/besoins' },
      { text: 'Mes dons', href: '/dons' },
      { text: 'Distribution', href: '/affectations/coordinateur' },
      { text: 'Indicateurs', href: '/indicateurs' },
      { text: 'Profil', href: '/profil' },
    ]);
    expect(fixture.nativeElement.textContent).not.toContain('Ma structure');
  });

  it('ferme le menu déroulant au clic extérieur, sur Échap et lors de la navigation', async () => {
    authStub.setSession(true, ['REPRESENTANT']);
    fixture.detectChanges();

    const trigger = clickDropdown(fixture, 'Structure');
    expect(trigger.getAttribute('aria-expanded')).toBe('true');

    document.body.click();
    fixture.detectChanges();
    expect(trigger.getAttribute('aria-expanded')).toBe('false');

    clickDropdown(fixture, 'Structure');
    expect(trigger.getAttribute('aria-expanded')).toBe('true');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(trigger.getAttribute('aria-expanded')).toBe('false');

    clickDropdown(fixture, 'Structure');
    expect(trigger.getAttribute('aria-expanded')).toBe('true');

    await router.navigateByUrl('/besoins');
    fixture.detectChanges();
    expect(trigger.getAttribute('aria-expanded')).toBe('false');
  });

  it('referme le menu déroulant si on clique une seconde fois sur son déclencheur', () => {
    authStub.setSession(true, ['ADMIN']);
    fixture.detectChanges();

    const trigger = clickDropdown(fixture, 'Administration');
    expect(trigger.getAttribute('aria-expanded')).toBe('true');

    trigger.click();
    fixture.detectChanges();
    expect(trigger.getAttribute('aria-expanded')).toBe('false');
  });
});
