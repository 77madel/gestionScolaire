import { EtatUe, ReglesEvaluationDto, ResultatDto, ResultatUeDto } from '../evaluations/evaluations.model';

/** Miroir de com.gestionscolaire.universite.web.JuryDtos (backend). */
export type StatutJury = 'PREPARE' | 'OUVERT' | 'SIGNE';
export type DecisionJury = 'VALIDE' | 'RATTRAPAGE' | 'AJOURNE' | 'DETTE' | 'EXCLUSION';

export interface CompteDto {
  id: string;
  nom: string;
  role: string;
}

export interface PvResumeDto {
  id: string;
  numero: string;
  version: number;
  signeLe: string;
  signePar: string;
  motif: string | null;
  enVigueur: boolean;
  publicationLe: string | null;
  publie: boolean;
}

export interface JuryDto {
  /** Absent : le jury n'est pas constitué. */
  id: string | null;
  anneeId: string;
  formationId: string;
  annee: string;
  formation: string;
  semestre: number;
  session: number;
  statut: StatutJury;
  presidentId: string | null;
  president: string | null;
  membreIds: string[];
  membres: string[];
  /** La personne connectée est membre ou présidente. */
  siege: boolean;
  preside: boolean;
  motifReouverture: string | null;
  manques: string[];
  pvs: PvResumeDto[];
}

export interface JurysDto {
  jurys: JuryDto[];
  comptes: CompteDto[];
}

export interface JurySaisie {
  anneeId: string;
  formationId: string;
  semestre: number;
  session: number;
  presidentId: string;
  membreIds: string[];
}

export interface PointsDto {
  ueId: string;
  ue: string;
  points: number;
  motif: string;
  accordePar: string;
}

export interface EtudiantJuryDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  niveau: number;
  resultat: ResultatDto;
  /** Moyenne qu'il faut à une UE pour être acquise, compensation comprise. */
  seuil: number;
  points: PointsDto[];
  manquants: number;
  detteMax: number;
  proposee: DecisionJury | null;
  possibles: DecisionJury[];
  decision: DecisionJury | null;
  motif: string | null;
}

export interface DeliberationDto {
  jury: JuryDto;
  /** Règles de la formation, point de départ d'une simulation. */
  regles: ReglesEvaluationDto;
  etudiants: EtudiantJuryDto[];
}

export interface EffetDto {
  inscriptionId: string;
  nom: string;
  moyenneAvant: number | null;
  moyenneApres: number | null;
  creditsAvant: number;
  creditsApres: number;
  avant: DecisionJury | null;
  apres: DecisionJury | null;
}

export interface SimulationDto {
  etudiants: number;
  effets: EffetDto[];
}

export interface LignePvDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  resultat: ResultatDto;
  decision: DecisionJury;
}

export interface PvDto {
  pv: PvResumeDto;
  lignes: LignePvDto[];
}

export interface MonResultatDto {
  annee: string;
  formation: string;
  semestre: number;
  session: number;
  resultat: ResultatDto;
  decision: DecisionJury;
}

export const STATUTS_JURY: Record<StatutJury, { libelle: string; badge: string }> = {
  PREPARE: { libelle: 'Constitué', badge: 'badge-statut badge-statut--bleu' },
  OUVERT: { libelle: 'Délibération ouverte', badge: 'badge-statut badge-statut--orange' },
  SIGNE: { libelle: 'Procès-verbal signé', badge: 'badge-statut badge-statut--vert' },
};

export const DECISIONS: Record<DecisionJury, { libelle: string; badge: string }> = {
  VALIDE: { libelle: 'Validé', badge: 'badge-statut badge-statut--vert' },
  RATTRAPAGE: { libelle: 'Rattrapage', badge: 'badge-statut badge-statut--orange' },
  AJOURNE: { libelle: 'Ajourné', badge: 'badge-statut badge-statut--rouge' },
  DETTE: { libelle: 'Passage avec dette', badge: 'badge-statut badge-statut--bleu' },
  EXCLUSION: { libelle: 'Exclusion', badge: 'badge-statut badge-statut--rouge' },
};

/** Devant un jury, une UE non validée n'est pas toujours un rattrapage. */
export const UES_JUGEES: Record<EtatUe, string> = {
  VALIDEE: 'validée',
  COMPENSEE: 'compensée',
  RECONNUE: 'déjà acquise',
  NON_VALIDEE: 'non validée',
  INCOMPLETE: 'notes en attente',
};

export function acquise(ue: ResultatUeDto): boolean {
  return ue.etat === 'VALIDEE' || ue.etat === 'COMPENSEE' || ue.etat === 'RECONNUE';
}

/** UE manquées de peu : à un point ou moins de la moyenne demandée (EF-JUR-03). */
export function uesLimites(e: EtudiantJuryDto): ResultatUeDto[] {
  return e.resultat.ues.filter((ue) => !acquise(ue) && ue.moyenne !== null && e.seuil - ue.moyenne <= 1);
}

/** Points qui amènent l'UE à la moyenne demandée ; 0 si la moyenne est déjà atteinte. */
export function pointsManquants(e: EtudiantJuryDto, ue: ResultatUeDto): number {
  return ue.moyenne === null ? 0 : Math.max(0, Math.round((e.seuil - ue.moyenne) * 100) / 100);
}

export function nomSession(session: number): string {
  return session === 1 ? 'Première session' : 'Rattrapage';
}
