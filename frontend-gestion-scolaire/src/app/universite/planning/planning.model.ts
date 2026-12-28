import { GroupeDto, TypeGroupe } from '../scolarite.model';

export type StatutSeance = 'PLANIFIEE' | 'FAITE' | 'REPORTEE' | 'ANNULEE';

/** Les dates et heures viennent du serveur sans fuseau : 2027-01-04T08:00:00. */
export interface SeanceDto {
  id: string;
  serieId: string | null;
  ecId: string;
  ecCode: string;
  ecIntitule: string;
  type: TypeGroupe;
  enseignantId: string;
  enseignant: string;
  salleId: string;
  salle: string;
  groupes: { id: string; type: TypeGroupe; code: string; formationId: string; semestre: number }[];
  debut: string;
  fin: string;
  statut: StatutSeance;
  publiee: boolean;
  remplacement: string | null;
  motif: string | null;
  /** Début de la séance que celle-ci rattrape. */
  rattrape: string | null;
  /** Début du rattrapage de cette séance. */
  rattrapeeLe: string | null;
  alertes: string[];
}

export interface PeriodeCoursDto {
  debut: string;
  fin: string;
}

export interface JourFerieDto {
  id?: string;
  libelle: string;
  debut: string;
  fin: string;
}

export interface IndisponibiliteDto {
  id?: string;
  enseignantId: string;
  enseignant?: string;
  debut: string;
  fin: string;
  jour: number | null;
  heureDebut: string | null;
  heureFin: string | null;
  motif: string | null;
}

export interface PlanningDto {
  seances: SeanceDto[];
  joursFeries: JourFerieDto[];
  periode: PeriodeCoursDto | null;
  aPublier: number;
}

export interface SeanceSaisieDto {
  anneeId: string;
  ecId: string;
  groupeIds: string[];
  enseignantId: string;
  salleId: string;
  dates: string[];
  heureDebut: string;
  heureFin: string;
  remplacement: string | null;
  confirme: boolean;
}

export interface RattrapageDto {
  salleId: string;
  date: string;
  heureDebut: string;
  heureFin: string;
  confirme: boolean;
}

/** Ce qu'il faut pour proposer l'emploi du temps d'un semestre. jours : 1 = lundi ... 7 = dimanche. */
export interface PropositionDemandeDto {
  jours: number[];
  heureDebut: string;
  heureFin: string;
  pauseDebut: string | null;
  pauseFin: string | null;
  duree: number;
}

export interface PropositionDto {
  seances: number;
  restes: { ec: string; groupe: string; heures: string; raison: string }[];
}

export interface VerificationDto {
  /** probleme null : la séance peut être placée ce jour-là. */
  occurrences: { date: string; probleme: string | null }[];
  avertissements: string[];
}

export interface EcPlanningDto {
  id: string;
  code: string;
  intitule: string;
  ue: string;
  promotion: string;
  heuresCm: number;
  heuresTd: number;
  heuresTp: number;
}

export interface AffectationCoursDto {
  id: string;
  enseignantId: string;
  enseignant: string;
  ecId: string;
  groupeId: string;
}

export interface VolumeDto {
  ecId: string;
  groupeId: string;
  prevues: number;
  planifiees: number;
  faites: number;
  aDeclarer: number;
}

export interface SemestrePlanningDto {
  periode: PeriodeCoursDto | null;
  ecs: EcPlanningDto[];
  groupes: GroupeDto[];
  enseignants: { id: string; nom: string; matricule: string }[];
  salles: { id: string; nom: string; capacite: number }[];
  affectations: AffectationCoursDto[];
  volumes: VolumeDto[];
}

/** Ce qui est affiché : un semestre d'une formation (et un groupe), un enseignant ou une salle. */
export interface FiltrePlanning {
  annee: string;
  du: string;
  au: string;
  formation: string | null;
  semestre: number | null;
  groupe: string | null;
  enseignant: string | null;
  salle: string | null;
}

/** Moment grisé dans la grille. */
export interface Blocage {
  date: string;
  heureDebut: string | null;
  heureFin: string | null;
  libelle: string;
}

export const STATUTS_SEANCE: Record<StatutSeance, { libelle: string; badge: string }> = {
  PLANIFIEE: { libelle: 'Planifiée', badge: 'badge-statut badge-statut--bleu' },
  FAITE: { libelle: 'Faite', badge: 'badge-statut badge-statut--vert' },
  REPORTEE: { libelle: 'Reportée', badge: 'badge-statut badge-statut--orange' },
  ANNULEE: { libelle: 'Annulée', badge: 'badge-statut badge-statut--rouge' },
};

export const JOURS_SEMAINE = ['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche'];

export function heure(instant: string): string {
  return instant.slice(11, 16);
}

/** « TD A, B », mais « TD1, TD2 » quand le nom du groupe dit déjà son type. */
export interface AffectationSaisieDto {
  enseignantId: string;
  ecId: string;
  groupeIds: string[];
  /** Motif, demandé quand la charge maximale est dépassée. */
  derogation: string | null;
}

/** Heures de service de l'année ; maximum absent s'il n'est pas fixé. */
export interface ChargeEnseignantDto {
  avant: number;
  apres: number;
  maximum: number | null;
}

export function nommerGroupes(type: TypeGroupe, codes: string[]): string {
  return (codes.every((c) => c.toUpperCase().startsWith(type)) ? '' : `${type} `) + codes.join(', ');
}

export function groupesDe(seance: SeanceDto): string {
  return nommerGroupes(seance.type, seance.groupes.map((g) => g.code));
}
