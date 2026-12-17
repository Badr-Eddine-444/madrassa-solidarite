import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DonResponse, PageResponse } from '../dons/dons.service';
import {
  AffectationResponse,
  DecisionRequest,
} from './affectations.service';

/** Aligné sur OperationResponse (service-dons-distribution, Sprint 3). */
export interface OperationResponse {
  id: string;
  reference: string;
  coordinateurId: string;
  statut: 'PLANIFIEE' | 'EN_COURS' | 'CLOTUREE';
  datePrevue: string | null;
  dateCloture: string | null;
  notes: string | null;
  dateCreation: string;
  dateModification: string;
  affectations: AffectationResponse[];
}

export interface OperationCreationRequest {
  datePrevue?: string | null;
  notes?: string | null;
}

/**
 * Appels REST du périmètre coordinateur (Sprint 5).
 * RM-03 offres non ciblées, RM-05 création d'affectation, RM-07 opérations.
 */
@Injectable({ providedIn: 'root' })
export class CoordinateurService {
  private readonly http = inject(HttpClient);

  /** Offres non ciblées encore disponibles (dons sans besoin cible). */
  donsNonCibles(page = 0, taille = 20): Observable<PageResponse<DonResponse>> {
    const params = new HttpParams().set('page', page).set('taille', taille);
    return this.http.get<PageResponse<DonResponse>>(`${environment.apiUrl}/dons/non-cibles`, { params });
  }

  /** Créer une affectation don → besoin (RM-05, verrou par besoin RM-06). */
  creerAffectation(
    donId: string,
    besoinId: string,
    quantite: number,
  ): Observable<AffectationResponse> {
    return this.http.post<AffectationResponse>(`${environment.apiUrl}/affectations`, {
      donId,
      besoinId,
      quantite,
    });
  }

  /** Créer une opération de distribution (RM-07). */
  creerOperation(demande: OperationCreationRequest): Observable<OperationResponse> {
    return this.http.post<OperationResponse>(`${environment.apiUrl}/operations`, demande);
  }

  listerOperations(
    statut?: string,
    page = 0,
    taille = 20,
  ): Observable<PageResponse<OperationResponse>> {
    let params = new HttpParams().set('page', page).set('taille', taille);
    if (statut) {
      params = params.set('statut', statut);
    }
    return this.http.get<PageResponse<OperationResponse>>(`${environment.apiUrl}/operations`, { params });
  }

  getOperation(id: string): Observable<OperationResponse> {
    return this.http.get<OperationResponse>(`${environment.apiUrl}/operations/${id}`);
  }

  /** Regrouper des affectations acceptées dans une opération (RM-07). */
  ajouterAffectations(
    operationId: string,
    affectationIds: string[],
  ): Observable<OperationResponse> {
    return this.http.post<OperationResponse>(`${environment.apiUrl}/operations/${operationId}/affectations`, {
      affectationIds,
    });
  }

  /** Avancer le statut (PLANIFIEE → EN_COURS → CLOTUREE, RM-09). */
  changerStatut(
    operationId: string,
    statut: OperationResponse['statut'],
  ): Observable<OperationResponse> {
    return this.http.put<OperationResponse>(`${environment.apiUrl}/operations/${operationId}/statut`, { statut });
  }
}

/** Réexport pour les écrans qui n'importent que le service coordinateur. */
export type { DecisionRequest };
