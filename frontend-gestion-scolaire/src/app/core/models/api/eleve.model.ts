import { StatutDossier, StatutScolarite } from './enums';

export interface EleveDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string;
  lieuNaissance: string | null;
  sexe: 'M' | 'F';
  photo: string | null;
  adresse: string | null;
  statutScolarite: StatutScolarite;
  statutDossier: StatutDossier;
  dateInscriptionInitiale: string;
  utilisateurId: string | null;
  /** Nombre de redoublements validés sur l'ensemble de la scolarité - cf. INS-04/INS-09. */
  nombreRedoublements: number;
  /** E-mail du compte de l'élève ; à la création, s'il est renseigné, un compte est créé et ses identifiants envoyés. */
  email?: string | null;
  matriculeOfficiel?: string | null;
  nina?: string | null;
  /** « Né vers » : seule l'année compte. */
  naissanceApproximative?: boolean | null;
  nationalite?: string | null;
  nomPere?: string | null;
  nomMere?: string | null;
  commune?: string | null;
  /** Null : pas encore demandé à la famille. */
  accordDonnees?: boolean | null;
  accordPhoto?: boolean | null;
  accordDate?: string | null;
  accordPar?: string | null;
}

/** Santé et handicap : la direction seulement. */
export interface SanteEleveDto {
  informationsUrgence: string | null;
  besoinsParticuliers: string | null;
  contactUrgence: string | null;
  modifieLe?: string | null;
}

export interface RechercheDoublonDto {
  eleveId?: string | null;
  nom: string;
  prenom: string;
  dateNaissance: string;
  naissanceApproximative?: boolean;
  nomPere?: string | null;
  nomMere?: string | null;
  telephones?: string[];
}

/** Élève déjà enregistré qui ressemble à celui qu'on saisit. */
export interface RessemblanceDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string;
  naissanceApproximative: boolean;
  nomPere: string | null;
  nomMere: string | null;
  photo: boolean;
  raisons: string[];
}

/** « 07/05/2013 », ou « vers 2013 » quand le jour n'est pas connu. */
export function naissance(e: { dateNaissance: string; naissanceApproximative?: boolean | null }): string {
  if (!e.dateNaissance) return '—';
  return e.naissanceApproximative ? `vers ${e.dateNaissance.slice(0, 4)}` : e.dateNaissance.split('-').reverse().join('/');
}
