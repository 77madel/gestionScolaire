/** Miroir de com.gestionscolaire.universite.web.ProgrammeDtos (backend). */
export interface SyllabusDto {
  ecId: string;
  code: string;
  intitule: string;
  formation: string;
  ue: string;
  semestre: number;
  credits: number;
  coefficient: number;
  heuresCm: number;
  heuresTd: number;
  heuresTp: number;
  heuresTpe: number;
  poidsControleContinu: number;
  poidsExamen: number;
  objectifs: string | null;
  plan: string | null;
  evaluation: string | null;
  bibliographie: string | null;
  /** Absente : le programme n'est pas encore rédigé. */
  modifieLe: string | null;
  modifiePar: string | null;
  modifiable: boolean;
}

export type SyllabusSaisie = Pick<SyllabusDto, 'objectifs' | 'plan' | 'evaluation' | 'bibliographie'>;

export const PARTIES_SYLLABUS: { cle: keyof SyllabusSaisie; nom: string; exemple: string; longueur: number }[] = [
  { cle: 'objectifs', nom: 'Objectifs', exemple: 'Ce que l’étudiant saura faire à la fin du cours', longueur: 5000 },
  { cle: 'plan', nom: 'Plan du cours', exemple: 'Chapitre 1 : ...', longueur: 10000 },
  { cle: 'evaluation', nom: 'Évaluation', exemple: 'Un devoir à mi-parcours, un projet en groupe', longueur: 5000 },
  { cle: 'bibliographie', nom: 'Bibliographie', exemple: 'Auteur, titre, éditeur, année', longueur: 5000 },
];

export interface UeReconnueDto {
  id: string;
  code: string;
  intitule: string;
  semestre: number;
  credits: number;
  moyenne: number | null;
}

export interface EquivalenceDto {
  id: string;
  /** JURY : UE déjà acquises ici, gardées par un redoublant. */
  nature: 'EQUIVALENCE' | 'JURY';
  origine: string;
  reference: string;
  decideeLe: string;
  commentaire: string | null;
  nomFichier: string | null;
  saisieLe: string;
  saisiePar: string | null;
  credits: number;
  ues: UeReconnueDto[];
}

export interface UePossibleDto {
  ueId: string;
  code: string;
  intitule: string;
  semestre: number;
  credits: number;
}

export interface EquivalencesDto {
  decision: string | null;
  /** Crédits annoncés par la commission d'admission. */
  creditsAnnonces: number | null;
  credits: number;
  equivalences: EquivalenceDto[];
  possibles: UePossibleDto[];
}

export interface EquivalenceSaisie {
  inscriptionId: string;
  origine: string;
  reference: string;
  decideeLe: string;
  commentaire: string | null;
  ues: { ueId: string; moyenne: number | null }[];
}

/** UE à cocher, rangées par semestre. */
export interface ChoixSemestre {
  semestre: number;
  ues: { ue: UePossibleDto; choisie: boolean; moyenne: number | null }[];
}

export function parSemestre(possibles: UePossibleDto[]): ChoixSemestre[] {
  return [...new Set(possibles.map((ue) => ue.semestre))].sort((a, b) => a - b)
    .map((semestre) => ({ semestre, ues: possibles.filter((ue) => ue.semestre === semestre).map((ue) => ({ ue, choisie: false, moyenne: null })) }));
}

export function creditsChoisis(choix: ChoixSemestre[]): number {
  return choix.flatMap((s) => s.ues).filter((l) => l.choisie).reduce((total, l) => total + l.ue.credits, 0);
}
