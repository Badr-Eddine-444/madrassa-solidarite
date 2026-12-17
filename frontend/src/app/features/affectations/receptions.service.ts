import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse } from '../dons/dons.service';

/** Aligné sur ReceptionResponse (service-dons-distribution, Sprint 3). */
export interface ReceptionResponse {
  id: string;
  affectationId: string;
  quantiteRecue: number;
  dateReception: string;
  conforme: boolean;
  commentaireEcart: string | null;
  confirmePar: string;
  dateCreation: string;
  cumulRecu: number;
  soldeRestant: number;
}

export interface ReceptionRequest {
  quantiteRecue: number;
  dateReception: string;
  conforme?: boolean | null;
  commentaireEcart?: string | null;
}

/**
 * Appels REST des réceptions (RM-08) : confirmation par le représentant de la
 * structure destinataire (§3.5 : jamais le coordinateur) et historique
 * append-only paginé.
 */
@Injectable({ providedIn: 'root' })
export class ReceptionsService {
  private readonly http = inject(HttpClient);

  confirmerReception(
    affectationId: string,
    demande: ReceptionRequest,
  ): Observable<ReceptionResponse> {
    return this.http.post<ReceptionResponse>(
      `${environment.apiUrl}/affectations/${affectationId}/receptions`,
      demande,
    );
  }

  historique(
    affectationId: string,
    page = 0,
    taille = 20,
  ): Observable<PageResponse<ReceptionResponse>> {
    const params = new HttpParams().set('page', page).set('taille', taille);
    return this.http.get<PageResponse<ReceptionResponse>>(
      `${environment.apiUrl}/affectations/${affectationId}/receptions`,
      { params },
    );
  }
}
