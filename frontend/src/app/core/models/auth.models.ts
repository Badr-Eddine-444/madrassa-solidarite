export type RoleCode = 'DONATEUR' | 'REPRESENTANT' | 'COORDINATEUR' | 'ADMIN';

export type StatutUtilisateur = 'ACTIF' | 'SUSPENDU';

export type TypeStructure = 'ECOLE' | 'ASSOCIATION';

export type StatutStructure = 'EN_ATTENTE' | 'VALIDEE' | 'REFUSEE' | 'SUSPENDUE';

export interface Utilisateur {
  id: string;
  nom: string;
  email: string;
  statut: StatutUtilisateur;
  structureId: string | null;
  roles: RoleCode[];
  dateCreation: string;
}

export interface StructureBeneficiaire {
  id: string;
  nom: string;
  type: TypeStructure;
  region: string;
  ville: string;
  contact: string;
  statut: StatutStructure;
  motif: string | null;
  dateValidation: string | null;
}

export interface AuthResponse {
  token: string;
  utilisateur: Utilisateur;
}

export interface InscriptionRequest {
  nom: string;
  email: string;
  motDePasse: string;
  roles?: RoleCode[];
}

export interface ConnexionRequest {
  email: string;
  motDePasse: string;
}

export interface UpdateProfilRequest {
  nom: string;
  nouveauMotDePasse?: string | null;
}

export interface CreateStructureRequest {
  nom: string;
  type: TypeStructure;
  region: string;
  ville: string;
  contact: string;
}

export interface ApiError {
  timestamp?: string;
  status: number;
  error: string;
  message: string;
  path: string;
}

export interface JwtClaims {
  sub: string;
  email?: string;
  roles?: RoleCode[];
  structureId?: string | null;
  exp?: number;
  iat?: number;
}
