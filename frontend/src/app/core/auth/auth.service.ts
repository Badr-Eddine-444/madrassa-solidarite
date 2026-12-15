import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AuthResponse,
  ConnexionRequest,
  InscriptionRequest,
  JwtClaims,
  RoleCode,
  UpdateProfilRequest,
  Utilisateur,
} from '../models/auth.models';

const TOKEN_STORAGE_KEY = 'madrassa_jwt_token';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  private readonly tokenSignal = signal<string | null>(this.readStoredToken());
  private readonly currentUserSignal = signal<Utilisateur | null>(
    this.buildInitialUserFromToken(this.tokenSignal())
  );

  readonly token = this.tokenSignal.asReadonly();
  readonly currentUser = this.currentUserSignal.asReadonly();

  readonly isAuthenticated = computed(() => {
    const t = this.tokenSignal();
    return !!t && !this.isTokenExpired(t);
  });

  readonly userRoles = computed<RoleCode[]>(() => {
    const user = this.currentUserSignal();
    if (user) {
      return user.roles;
    }
    const claims = this.getDecodedClaims();
    return claims?.roles ?? [];
  });

  inscription(payload: InscriptionRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/auth/inscription`, payload)
      .pipe(tap((response) => this.persistAuth(response)));
  }

  connexion(payload: ConnexionRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiUrl}/auth/connexion`, payload)
      .pipe(tap((response) => this.persistAuth(response)));
  }

  deconnexion(): void {
    localStorage.removeItem(TOKEN_STORAGE_KEY);
    this.tokenSignal.set(null);
    this.currentUserSignal.set(null);
  }

  getProfil(): Observable<Utilisateur> {
    return this.http
      .get<Utilisateur>(`${this.apiUrl}/utilisateurs/moi`)
      .pipe(tap((user) => this.currentUserSignal.set(user)));
  }

  updateProfil(payload: UpdateProfilRequest): Observable<Utilisateur> {
    return this.http
      .put<Utilisateur>(`${this.apiUrl}/utilisateurs/moi`, payload)
      .pipe(tap((user) => this.currentUserSignal.set(user)));
  }

  getToken(): string | null {
    const t = this.tokenSignal();
    if (!t || this.isTokenExpired(t)) {
      return null;
    }
    return t;
  }

  getDecodedClaims(rawToken?: string | null): JwtClaims | null {
    const token = rawToken ?? this.tokenSignal();
    if (!token) {
      return null;
    }
    const parts = token.split('.');
    if (parts.length !== 3) {
      return null;
    }
    try {
      const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
      const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
      const binary = atob(padded);
      const bytes = Uint8Array.from(binary, (c) => c.charCodeAt(0));
      const json = new TextDecoder().decode(bytes);
      return JSON.parse(json) as JwtClaims;
    } catch {
      return null;
    }
  }

  hasRole(role: RoleCode): boolean {
    if (!this.isAuthenticated()) {
      return false;
    }
    return this.userRoles().includes(role);
  }

  hasAnyRole(roles: RoleCode[]): boolean {
    if (!this.isAuthenticated()) {
      return false;
    }
    const current = this.userRoles();
    return roles.some((r) => current.includes(r));
  }

  isTokenExpired(token: string): boolean {
    const claims = this.getDecodedClaims(token);
    if (!claims || typeof claims.exp !== 'number') {
      return true;
    }
    return Date.now() >= claims.exp * 1000;
  }

  private persistAuth(response: AuthResponse): void {
    localStorage.setItem(TOKEN_STORAGE_KEY, response.token);
    this.tokenSignal.set(response.token);
    this.currentUserSignal.set(response.utilisateur);
  }

  private readStoredToken(): string | null {
    try {
      const stored = localStorage.getItem(TOKEN_STORAGE_KEY);
      if (!stored || this.isTokenExpired(stored)) {
        localStorage.removeItem(TOKEN_STORAGE_KEY);
        return null;
      }
      return stored;
    } catch {
      return null;
    }
  }

  private buildInitialUserFromToken(token: string | null): Utilisateur | null {
    if (!token) {
      return null;
    }
    const claims = this.getDecodedClaims(token);
    if (!claims?.sub) {
      return null;
    }
    return {
      id: claims.sub,
      nom: claims.email ?? 'Utilisateur',
      email: claims.email ?? '',
      statut: 'ACTIF',
      structureId: claims.structureId ?? null,
      roles: claims.roles ?? [],
      dateCreation: '',
    };
  }
}
