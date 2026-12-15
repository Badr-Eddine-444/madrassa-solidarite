import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

/**
 * Modèles alignés sur les DTO Java de service-dons-distribution :
 * DonResponse / PageResponse (contrats Sprint 1-3, inchangés).
 */
export interface DonResponse {
  id: string;
  donateurId: string;
  besoinCibleId: string | null;
  categorieCode: string;
  quantiteProposee: number;
  quantiteAcceptee: number;
  quantiteAffectee: number;
  quantiteRecue: number;
  soldeDisponible: number;
  unite: string;
  etatDescriptif: string | null;
  statut: string;
  dateCreation: string;
  dateAnnulation: string | null;
  motifAnnulation: string | null;
}

export interface PageResponse<T> {
  contenu: T[];
  page: number;
  taille: number;
  totalElements: number;
  totalPages: number;
}

export interface DonCreationRequest {
  categorieCode: string;
  quantiteProposee: number;
  unite: string;
  besoinCibleId?: string | null;
  etatDescriptif?: string | null;
}

/**
 * Appels REST du périmètre dons (service-dons-distribution, Sprint 4).
 * Le préfixe /api passe par la Gateway ; l'intercepteur JWT collectif
 * (core/auth) ajoutera l'en-tête d'authentification quand il sera livré —
 * ce service ne touche ni à l'auth ni à l'intercepteur (périmètre Yassir).
 */
@Injectable({ providedIn: 'root' })
export class DonsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api/v1/dons';

  proposerDon(demande: DonCreationRequest): Observable<DonResponse> {
    return this.http.post<DonResponse>(this.baseUrl, demande);
  }

  mesDons(statut?: string, page = 0, taille = 20): Observable<PageResponse<DonResponse>> {
    let params = new HttpParams().set('page', page).set('taille', taille);
    if (statut) {
      params = params.set('statut', statut);
    }
    return this.http.get<PageResponse<DonResponse>>(`${this.baseUrl}/mes-dons`, { params });
  }

  annulerDon(id: string, motif: string): Observable<DonResponse> {
    return this.http.post<DonResponse>(`${this.baseUrl}/${id}/annulation`, { motif });
  }
}
