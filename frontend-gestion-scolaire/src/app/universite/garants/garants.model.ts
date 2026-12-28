import { LienGarant } from '../scolarite.model';

/** Miroirs de com.gestionscolaire.universite.web.GarantDtos (backend). */

export type PartGarant = 'resultats' | 'paiements' | 'absences';

/** Ce que l'étudiant accepte de montrer. */
export type AccordDto = Record<PartGarant, boolean>;

export const PARTS: { code: PartGarant; libelle: string }[] = [
  { code: 'resultats', libelle: 'Résultats' },
  { code: 'paiements', libelle: 'Paiements' },
  { code: 'absences', libelle: 'Absences' },
];

export interface GarantDto {
  id: string;
  eleveId: string;
  matricule: string;
  etudiant: string;
  garant: string;
  lien: LienGarant;
  telephone: string | null;
  email: string;
  /** Le garant a choisi son mot de passe. */
  active: boolean;
  /** Jour où l'accord de l'étudiant devient nécessaire ; null s'il est majeur. */
  majeurLe: string | null;
  accord: AccordDto;
  accordLe: string | null;
  /** Null pour l'étudiant lui-même. */
  accordPar: string | null;
}

export interface GarantSaisieDto {
  matricule: string;
  nom: string;
  prenom: string;
  lien: LienGarant | null;
  telephone: string;
  email: string;
  accord: AccordDto;
}

export interface EtudiantGarantDto {
  matricule: string;
  etudiant: string;
  majeurLe: string | null;
  garantNom: string | null;
  garantLien: LienGarant | null;
  garantTelephone: string | null;
}

export interface MonGarantDto {
  id: string;
  garant: string;
  lien: LienGarant;
  telephone: string | null;
  majeurLe: string | null;
  accord: AccordDto;
}

export interface EtudiantSuiviDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  formation: string | null;
  niveau: number | null;
  annee: string | null;
  visible: AccordDto;
}

/** Parties accordées, en clair. */
export function decrireAccord(accord: AccordDto): string {
  return PARTS.filter((p) => accord[p.code]).map((p) => p.libelle).join(', ') || 'Rien';
}
