import { HttpErrorResponse } from '@angular/common/http';
import { SeanceDto } from '../planning/planning.model';

export type StatutPresence = 'PRESENT' | 'ABSENT' | 'RETARD' | 'DISPENSE';
export type NiveauAssiduite = 'NORMAL' | 'ALERTE' | 'EXCLUSION';
export type StatutJustificatif = 'DEPOSE' | 'ACCEPTE' | 'REFUSE';

/** L'enseignant fait l'appel de ouverture à limite ; ensuite, le personnel seul, avec un motif. */
export interface SeanceAppelDto {
  seance: SeanceDto;
  ouverture: string;
  limite: string;
  faitLe: string | null;
  etudiants: number;
  absents: number;
  retards: number;
}

export interface LigneAppelDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  statut: StatutPresence | null;
  minutesRetard: number | null;
  saisieLe: string | null;
  justifiee: boolean;
}

export interface FeuilleAppelDto {
  seance: SeanceDto;
  ouverture: string;
  limite: string;
  version: number;
  faitLe: string | null;
  faitPar: string | null;
  modifiable: boolean;
  lignes: LigneAppelDto[];
}

export interface LigneSaisieDto {
  inscriptionId: string;
  statut: StatutPresence;
  minutesRetard: number | null;
}

export interface AppelSaisieDto {
  version: number;
  remplacer: boolean;
  motif: string | null;
  /** Heure de la saisie, pour un appel fait à temps mais envoyé après la limite. */
  saisiLe?: string;
  lignes: LigneSaisieDto[];
}

export interface ReglagePresenceDto {
  delaiHeures: number;
  seuilAlerte: number | null;
  seuilExclusion: number | null;
}

export interface HeuresPresenceDto {
  suivies: number;
  justifiees: number;
  nonJustifiees: number;
  retards: number;
  taux: number | null;
}

export interface AssiduiteEcDto {
  ecId: string;
  code: string;
  intitule: string;
  semestre: number;
  heuresPrevues: number;
  heures: HeuresPresenceDto;
  niveau: NiveauAssiduite;
}

export interface AssiduiteEtudiantDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  total: HeuresPresenceDto;
  niveau: NiveauAssiduite;
  cours: AssiduiteEcDto[];
}

export interface AssiduiteSemestreDto {
  reglage: ReglagePresenceDto;
  etudiants: AssiduiteEtudiantDto[];
}

export interface AbsenceDto {
  seanceId: string;
  ec: string;
  debut: string;
  fin: string;
  statut: StatutPresence;
  minutesRetard: number | null;
  justifiee: boolean;
}

export interface JustificatifDto {
  id: string;
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  debut: string;
  fin: string;
  motif: string;
  nomFichier: string | null;
  statut: StatutJustificatif;
  deposeLe: string;
  decisionMotif: string | null;
  decideLe: string | null;
  decidePar: string | null;
  /** Absences que ces dates couvrent. */
  seances: number;
}

export interface JustificatifSaisie {
  /** Seulement au guichet : l'étudiant connecté dépose pour lui-même. */
  matricule: string | null;
  debut: string;
  fin: string;
  motif: string;
  fichier: File | null;
}

export interface MesAbsencesDto {
  reglage: ReglagePresenceDto;
  cours: AssiduiteEcDto[];
  absences: AbsenceDto[];
  justificatifs: JustificatifDto[];
}

/** Appel gardé sur cet appareil : en cours de saisie, ou en attente d'envoi. */
export interface AppelLocal {
  seanceId: string;
  cours: string;
  debut: string;
  limite: string;
  saisie: AppelSaisieDto;
  saisiLe: string;
  aEnvoyer: boolean;
  /** Réponse du serveur s'il n'a pas accepté l'envoi. */
  refus: string | null;
}

export const STATUTS_PRESENCE: { valeur: StatutPresence; libelle: string; classe: string }[] = [
  { valeur: 'PRESENT', libelle: 'Présent', classe: 'btn-statut--vert' },
  { valeur: 'ABSENT', libelle: 'Absent', classe: 'btn-statut--rouge' },
  { valeur: 'RETARD', libelle: 'Retard', classe: 'btn-statut--orange' },
  { valeur: 'DISPENSE', libelle: 'Dispensé', classe: 'btn-statut--gris' },
];

export const NIVEAUX_ASSIDUITE: Record<NiveauAssiduite, { libelle: string; badge: string }> = {
  NORMAL: { libelle: 'Normal', badge: 'badge-statut badge-statut--vert' },
  ALERTE: { libelle: 'Proche du seuil', badge: 'badge-statut badge-statut--orange' },
  EXCLUSION: { libelle: 'Seuil atteint', badge: 'badge-statut badge-statut--rouge' },
};

export const STATUTS_JUSTIFICATIF: Record<StatutJustificatif, { libelle: string; badge: string }> = {
  DEPOSE: { libelle: 'À examiner', badge: 'badge-statut badge-statut--orange' },
  ACCEPTE: { libelle: 'Accepté', badge: 'badge-statut badge-statut--vert' },
  REFUSE: { libelle: 'Refusé', badge: 'badge-statut badge-statut--rouge' },
};

/** Le serveur n'a pas pu être joint : l'envoi peut être recommencé tel quel. */
export function estCoupure(erreur: unknown): boolean {
  const cause = erreur instanceof Error ? erreur.cause : erreur;
  return cause instanceof HttpErrorResponse && [0, 502, 503, 504].includes(cause.status);
}
