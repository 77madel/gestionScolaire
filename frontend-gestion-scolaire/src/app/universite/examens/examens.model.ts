import type { DatesDto, TypeEpreuve } from '../evaluations/evaluations.model';

/** Miroir de com.gestionscolaire.universite.web.ExamenDtos (backend). */
export interface SalleExamenDto {
  salleId: string;
  nom: string;
  places: number;
  occupees: number;
  surveillants: string[];
}

export interface OrganisationDto {
  debut: string;
  fin: string;
  anonyme: boolean;
  levee: boolean;
  publieLe: string | null;
  salles: SalleExamenDto[];
}

export interface ExamenDto {
  evaluationId: string;
  ecId: string;
  code: string;
  cours: string;
  intitule: string;
  type: TypeEpreuve;
  date: string;
  /** Absent tant que la liste de rattrapage n'est pas connue. */
  etudiants: number | null;
  organisation: OrganisationDto | null;
  modifiable: boolean;
  notes: boolean;
  /** Ce qui empêche d'envoyer les convocations. */
  manques: string[];
}

export interface SalleChoixDto {
  id: string;
  nom: string;
  capacite: number;
}

export interface SurveillantChoixDto {
  id: string;
  nom: string;
}

export interface ExamensDto {
  session: DatesDto;
  rattrapage: DatesDto;
  examens: ExamenDto[];
  sansExamen: string[];
  salles: SalleChoixDto[];
  surveillants: SurveillantChoixDto[];
}

export interface SalleSaisie {
  salleId: string;
  places: number;
  surveillants: string[];
}

export interface OrganisationSaisie {
  debut: string;
  fin: string;
  anonyme: boolean;
  salles: SalleSaisie[];
}

export interface SurveillanceDto {
  evaluationId: string;
  salleId: string;
  cours: string;
  intitule: string;
  debut: string;
  fin: string;
  salle: string;
  etudiants: number;
  collegues: string[];
}

/** Choisit les plus grandes salles d'abord, jusqu'à ce que chacun ait une place. */
export function proposerSalles(salles: SalleChoixDto[], etudiants: number): SalleSaisie[] {
  const choix: SalleSaisie[] = [];
  let restants = etudiants;
  for (const s of [...salles].sort((a, b) => b.capacite - a.capacite)) {
    if (restants <= 0) break;
    choix.push({ salleId: s.id, places: s.capacite, surveillants: [] });
    restants -= s.capacite;
  }
  return choix;
}
