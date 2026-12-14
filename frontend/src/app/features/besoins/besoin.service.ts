import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  Besoin,
  BesoinFilters,
  CategorieMateriel,
  CreateBesoinRequest,
  PageResponse,
  UpdateBesoinRequest,
} from './besoin.models';

@Injectable({
  providedIn: 'root',
})
export class BesoinService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  getCategories(): Observable<CategorieMateriel[]> {
    return this.http.get<CategorieMateriel[]>(`${this.apiUrl}/categories`);
  }

  getPublicBesoins(
    filters: BesoinFilters = {},
    page = 0,
    size = 9
  ): Observable<PageResponse<Besoin>> {
    let params = new HttpParams()
      .set('page', page.toString())
      .set('size', size.toString());

    if (filters.categorieId !== null && filters.categorieId !== undefined && filters.categorieId !== '') {
      params = params.set('categorieId', String(filters.categorieId));
    }
    if (filters.region && filters.region.trim()) {
      params = params.set('region', filters.region.trim());
    }
    if (filters.ville && filters.ville.trim()) {
      params = params.set('ville', filters.ville.trim());
    }
    if (filters.priorite) {
      params = params.set('priorite', filters.priorite);
    }

    return this.http.get<PageResponse<Besoin>>(`${this.apiUrl}/besoins`, { params });
  }

  getBesoinById(id: string): Observable<Besoin> {
    return this.http.get<Besoin>(`${this.apiUrl}/besoins/${id}`);
  }

  getMesBesoins(): Observable<Besoin[]> {
    return this.http.get<Besoin[]>(`${this.apiUrl}/besoins/mes-besoins`);
  }

  createBesoin(payload: CreateBesoinRequest): Observable<Besoin> {
    return this.http.post<Besoin>(`${this.apiUrl}/besoins`, payload);
  }

  updateBesoin(id: string, payload: UpdateBesoinRequest): Observable<Besoin> {
    return this.http.put<Besoin>(`${this.apiUrl}/besoins/${id}`, payload);
  }

  publierBesoin(id: string): Observable<Besoin> {
    return this.http.post<Besoin>(`${this.apiUrl}/besoins/${id}/publier`, {});
  }

  cloturerBesoin(id: string): Observable<Besoin> {
    return this.http.post<Besoin>(`${this.apiUrl}/besoins/${id}/cloturer`, {});
  }

  annulerBesoin(id: string): Observable<Besoin> {
    return this.http.post<Besoin>(`${this.apiUrl}/besoins/${id}/annuler`, {});
  }
}
