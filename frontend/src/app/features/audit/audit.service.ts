import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse } from '../dons/dons.service';

/** Aligné sur EvenementAuditResponse (service-audit-statistiques). */
export interface EvenementAuditResponse {
  id: string;
  sourceService: string;
  acteurId: string | null;
  action: string;
  cibleType: string;
  cibleId: string;
  details: string | null;
  horodatage: string;
}

/** Aligné sur IndicateurResponse (F9, référentiel §7.3). */
export interface IndicateurResponse {
  id: string;
  cle: string;
  categorieCode: string | null;
  region: string | null;
  structureId: string | null;
  valeur: number;
  dateModification: string;
}

/** Filtres du journal d'audit (endpoint GET /api/v1/audit/evenements, ADMIN). */
export interface AuditFiltres {
  action?: string;
  cibleType?: string;
  debut?: string;
  fin?: string;
}

/**
 * Consultation du journal d'audit (RM-12, réservée ADMIN) et lecture des
 * indicateurs publics (F9, sans authentification — aucune donnée personnelle).
 */
@Injectable({ providedIn: 'root' })
export class AuditService {
  private readonly http = inject(HttpClient);

  consulterJournal(
    filtres: AuditFiltres,
    page = 0,
    taille = 20,
  ): Observable<PageResponse<EvenementAuditResponse>> {
    let params = new HttpParams().set('page', page).set('taille', taille);
    if (filtres.action) {
      params = params.set('action', filtres.action);
    }
    if (filtres.cibleType) {
      params = params.set('cibleType', filtres.cibleType);
    }
    if (filtres.debut) {
      params = params.set('debut', filtres.debut);
    }
    if (filtres.fin) {
      params = params.set('fin', filtres.fin);
    }
    return this.http.get<PageResponse<EvenementAuditResponse>>(
      `${environment.apiUrl}/audit/evenements`,
      { params },
    );
  }

  /** Lecture publique des indicateurs agrégés (aucune donnée personnelle). */
  consulterIndicateurs(cle?: string): Observable<IndicateurResponse[]> {
    const params = cle ? new HttpParams().set('cle', cle) : new HttpParams();
    return this.http.get<IndicateurResponse[]>(`${environment.apiUrl}/audit/indicateurs`, { params });
  }
}
