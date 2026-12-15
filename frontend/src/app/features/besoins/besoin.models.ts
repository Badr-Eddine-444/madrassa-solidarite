export type PrioriteBesoin = 'BASSE' | 'NORMALE' | 'HAUTE' | 'URGENTE';

export type StatutBesoin = 'BROUILLON' | 'PUBLIE' | 'CLOTURE' | 'ANNULE';

export type EtatCouverture = 'NON_COUVERT' | 'PARTIELLEMENT_COUVERT' | 'COUVERT';

export interface CategorieMateriel {
  id: number;
  libelle: string;
  uniteParDefaut: string;
}

export interface Besoin {
  id: string;
  structureId: string;
  categorieId: number;
  categorieLibelle: string;
  titre: string;
  description: string | null;
  quantiteDemandee: number;
  unite: string;
  priorite: PrioriteBesoin;
  region: string;
  ville: string;
  echeance: string | null;
  statut: StatutBesoin;
  version: number;
  dateCreation: string;
  quantiteCouverte: number;
  etatCouverture: EtatCouverture;
}

export interface CreateBesoinRequest {
  categorieId: number;
  titre: string;
  description?: string | null;
  quantiteDemandee: number;
  unite?: string | null;
  priorite: PrioriteBesoin;
  region: string;
  ville: string;
  echeance?: string | null;
}

export type UpdateBesoinRequest = CreateBesoinRequest;

export interface BesoinFilters {
  categorieId?: number | string | null;
  region?: string | null;
  ville?: string | null;
  priorite?: PrioriteBesoin | '' | null;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first?: boolean;
  last?: boolean;
}
