import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse } from '../dons/dons.service';

/** Aligné sur AffectationResponse (service-dons-distribution). */
export interface AffectationResponse {
  id: string;
  donId: string;
  besoinId: string;
  structureId: string;
  operationId: string | null;
  quantiteAffectee: number;
  quantiteAcceptee: number | null;
  decision: 'EN_ATTENTE' | 'ACCEPTEE' | 'PARTIELLEMENT_ACCEPTEE' | 'REFUSEE';
  motifDecision: string | null;
  dateDecision: string | null;
  decidePar: string | null;
  statut: string;
  dateCreation: string;
  dateModification: string;
}

export interface DecisionRequest {
  decision: 'ACCEPTEE' | 'PARTIELLEMENT_ACCEPTEE' | 'REFUSEE';
  quantiteAcceptee?: number | null;
  motif?: string | null;
}

/**
 * Appels REST des affectations à décider (Sprint 2 backend, écran Sprint 4).
 * RM-04 : motif obligatoire en cas de refus ; acceptation partielle bornée.
 */
@Injectable({ providedIn: 'root' })
export class AffectationsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/affectations`;

  aDecider(page = 0, taille = 20): Observable<PageResponse<AffectationResponse>> {
    return this.http.get<PageResponse<AffectationResponse>>(`${this.baseUrl}/a-decider`, {
      params: { page, taille },
    });
  }

  /** Décisions enregistrées (utilisé par l'écran coordinateur). */
  decider(id: string, demande: DecisionRequest): Observable<AffectationResponse> {
    return this.http.post<AffectationResponse>(`${this.baseUrl}/${id}/decision`, demande);
  }

  /** Affectations acceptées non regroupées, pour le coordinateur (RM-07). */
  disponibles(page = 0, taille = 20): Observable<PageResponse<AffectationResponse>> {
    return this.http.get<PageResponse<AffectationResponse>>(`${this.baseUrl}/disponibles`, {
      params: { page, taille },
    });
  }

  /** Affectations actives de la structure du représentant (réceptions, RM-08). */
  mesAffectations(page = 0, taille = 20): Observable<PageResponse<AffectationResponse>> {
    return this.http.get<PageResponse<AffectationResponse>>(`${this.baseUrl}/mes-affectations`, {
      params: { page, taille },
    });
  }
}
