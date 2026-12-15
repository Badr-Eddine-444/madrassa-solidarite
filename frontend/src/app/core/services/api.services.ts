import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  CreateStructureRequest,
  RoleCode,
  StatutStructure,
  StatutUtilisateur,
  StructureBeneficiaire,
  Utilisateur,
} from '../models/auth.models';

@Injectable({
  providedIn: 'root',
})
export class StructureApiService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  creerStructure(payload: CreateStructureRequest): Observable<StructureBeneficiaire> {
    return this.http.post<StructureBeneficiaire>(`${this.apiUrl}/structures`, payload);
  }

  getStructure(id: string): Observable<StructureBeneficiaire> {
    return this.http.get<StructureBeneficiaire>(`${this.apiUrl}/structures/${id}`);
  }
}

@Injectable({
  providedIn: 'root',
})
export class AdminApiService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = environment.apiUrl;

  listStructures(statut?: StatutStructure | ''): Observable<StructureBeneficiaire[]> {
    let params = new HttpParams();
    if (statut) {
      params = params.set('statut', statut);
    }
    return this.http.get<StructureBeneficiaire[]>(`${this.apiUrl}/admin/structures`, { params });
  }

  validerStructure(id: string): Observable<StructureBeneficiaire> {
    return this.http.put<StructureBeneficiaire>(`${this.apiUrl}/admin/structures/${id}/valider`, {});
  }

  refuserStructure(id: string, motif: string): Observable<StructureBeneficiaire> {
    return this.http.put<StructureBeneficiaire>(`${this.apiUrl}/admin/structures/${id}/refuser`, {
      motif,
    });
  }

  suspendreStructure(id: string, motif?: string): Observable<StructureBeneficiaire> {
    return this.http.put<StructureBeneficiaire>(`${this.apiUrl}/admin/structures/${id}/suspendre`, {
      motif: motif || null,
    });
  }

  listUtilisateurs(): Observable<Utilisateur[]> {
    return this.http.get<Utilisateur[]>(`${this.apiUrl}/admin/utilisateurs`);
  }

  updateRoles(id: string, roles: RoleCode[]): Observable<Utilisateur> {
    return this.http.put<Utilisateur>(`${this.apiUrl}/admin/utilisateurs/${id}/roles`, { roles });
  }

  updateStatutUtilisateur(id: string, statut: StatutUtilisateur): Observable<Utilisateur> {
    return this.http.put<Utilisateur>(`${this.apiUrl}/admin/utilisateurs/${id}/suspendre`, {
      statut,
    });
  }
}
