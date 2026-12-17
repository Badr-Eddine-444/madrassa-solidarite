import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { map } from 'rxjs/operators';
import { environment } from '../../../environments/environment';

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

/** Référentiel des catégories (GET /api/v1/dons/categories, mon backend). */
export interface CategorieMateriel {
  code: string;
  libelle: string;
  uniteReference: string;
}

/** Besoin publié chez Badr (GET /api/v1/besoins, lecture publique). */
export interface BesoinPublic {
  id: string;
  titre: string;
  categorieLibelle: string | null;
  quantiteDemandee: number;
  unite: string;
  statut: string;
}

/** Page Spring Data de service-besoins (format collectif de Badr). */
export interface PageSpring<T> {
  content: T[];
  totalElements: number;
}

/**
 * Appels REST du périmètre dons (service-dons-distribution, Sprint 4).
 * Base = environment.apiUrl : l'intercepteur JWT collectif branchera
 * Authorization: Bearer sur ces URLs (startsWith apiUrl). Ce service ne
 * touche ni à l'auth ni à l'intercepteur (périmètre Yassir).
 */
@Injectable({ providedIn: 'root' })
export class DonsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/dons`;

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

  /** Référentiel réel des catégories actives (mon backend, RM-11). */
  categories(): Observable<CategorieMateriel[]> {
    return this.http.get<CategorieMateriel[]>(`${this.baseUrl}/categories`);
  }

  /**
   * Besoins publiés chez Badr (lecture publique, routé par la Gateway).
   * Sert uniquement à préremplir le sélecteur « besoin ciblé » ; la
   * compatibilité RM-11 reste validée côté backend.
   */
  besoinsPublies(): Observable<BesoinPublic[]> {
    return this.http
      .get<PageSpring<BesoinPublic>>(`${environment.apiUrl}/besoins?page=0&size=50`)
      .pipe(map((page) => page.content ?? []));
  }
}
