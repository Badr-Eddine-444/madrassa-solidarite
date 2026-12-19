import {
  Component,
  DestroyRef,
  ElementRef,
  HostListener,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { filter } from 'rxjs';
import { NotificationService } from '../../../shared/services/notification.service';
import { AuthService } from '../../auth/auth.service';

export type DropdownKey = 'admin' | 'structure' | 'receptions';

const ADMIN_ROUTES = ['/admin/structures', '/admin/utilisateurs', '/audit'];
const STRUCTURE_ROUTES = ['/ma-structure', '/mes-besoins'];
const RECEPTIONS_ROUTES = ['/affectations/decider', '/affectations/receptions'];

@Component({
  selector: 'app-header',
  imports: [RouterLink, RouterLinkActive],
  templateUrl: './header.html',
  styleUrl: './header.scss',
})
export class Header {
  protected readonly authService = inject(AuthService);
  private readonly router = inject(Router);
  private readonly notificationService = inject(NotificationService);
  private readonly elementRef = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly menuOpen = signal(false);
  protected readonly openDropdown = signal<DropdownKey | null>(null);
  private readonly currentUrl = signal(this.router.url);

  // La vue ADMIN affiche uniquement Besoins, Administration, Indicateurs, Profil et Déconnexion.
  protected readonly isAdmin = computed(() => this.authService.hasRole('ADMIN'));
  protected readonly showDonateurLink = computed(
    () => !this.isAdmin() && this.authService.hasRole('DONATEUR')
  );
  protected readonly showCoordinateurLink = computed(
    () => !this.isAdmin() && this.authService.hasRole('COORDINATEUR')
  );
  protected readonly showRepresentantMenus = computed(
    () => !this.isAdmin() && this.authService.hasRole('REPRESENTANT')
  );

  protected readonly isAdminActive = computed(() =>
    ADMIN_ROUTES.some((route) => this.matchesRoute(this.currentUrl(), route))
  );
  protected readonly isStructureActive = computed(() =>
    STRUCTURE_ROUTES.some((route) => this.matchesRoute(this.currentUrl(), route))
  );
  protected readonly isReceptionsActive = computed(() =>
    RECEPTIONS_ROUTES.some((route) => this.matchesRoute(this.currentUrl(), route))
  );

  constructor() {
    this.router.events
      .pipe(
        filter((event): event is NavigationEnd => event instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((event) => {
        this.currentUrl.set(event.urlAfterRedirects);
        this.closeAll();
      });
  }

  toggleMenu(): void {
    this.menuOpen.update((open) => {
      const next = !open;
      if (!next) {
        this.openDropdown.set(null);
      }
      return next;
    });
  }

  toggleDropdown(key: DropdownKey): void {
    this.openDropdown.update((current) => (current === key ? null : key));
  }

  closeDropdown(): void {
    this.openDropdown.set(null);
  }

  closeAll(): void {
    this.menuOpen.set(false);
    this.openDropdown.set(null);
  }

  deconnexion(): void {
    this.authService.deconnexion();
    this.closeAll();
    this.notificationService.info('Vous êtes déconnecté.');
    this.router.navigate(['/connexion']);
  }

  @HostListener('document:click', ['$event'])
  onDocumentClick(event: MouseEvent): void {
    const target = event.target as Node | null;
    if (this.openDropdown() && target && !this.elementRef.nativeElement.contains(target)) {
      this.openDropdown.set(null);
    }
  }

  @HostListener('document:keydown.escape')
  onEscapeKey(): void {
    if (this.openDropdown() || this.menuOpen()) {
      this.closeAll();
    }
  }

  private matchesRoute(url: string, path: string): boolean {
    const cleanUrl = url.split(/[?#]/, 1)[0];
    return cleanUrl === path || cleanUrl.startsWith(`${path}/`);
  }
}
