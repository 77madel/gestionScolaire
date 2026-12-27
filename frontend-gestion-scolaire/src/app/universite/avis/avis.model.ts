/** Contrats de l'API des avis des étudiants (EF-ENS-09). */

export type EtatEnquete = 'A_VENIR' | 'OUVERTE' | 'TERMINEE';

export const ETATS_ENQUETE: Record<EtatEnquete, { libelle: string; badge: string }> = {
  A_VENIR: { libelle: 'À venir', badge: 'badge-statut badge-statut--bleu' },
  OUVERTE: { libelle: 'Ouverte', badge: 'badge-statut badge-statut--vert' },
  TERMINEE: { libelle: 'Terminée', badge: 'badge-statut badge-statut--gris' },
};

/** Notes de 1 à 5, dans l'ordre. */
export const REPONSES = ["Pas du tout d'accord", "Plutôt pas d'accord", 'Moyennement', "Plutôt d'accord", "Tout à fait d'accord"];

export interface ReglageEnqueteDto {
  questions: string[];
  minimum: number;
  commentaires: boolean;
}

export interface EnqueteSaisieDto {
  annee: string;
  titre: string;
  formation: string | null;
  semestre: number | null;
  debut: string;
  fin: string;
}

export interface EnqueteDto {
  id: string;
  anneeId: string;
  titre: string;
  formationId: string | null;
  formation: string | null;
  semestre: number | null;
  debut: string;
  fin: string;
  etat: EtatEnquete;
  minimum: number;
  commentaires: boolean;
  supprimable: boolean;
}

export interface ResultatQuestionDto {
  question: string;
  notes: number[];
  moyenne: number;
}

export interface ResultatCoursDto {
  ecCode: string;
  ecIntitule: string;
  enseignantId: string;
  enseignant: string;
  reponses: number;
  attendues: number;
  moyenne: number | null;
  /** Absentes tant que l'enquête est ouverte, ou quand il n'y a pas assez de réponses. */
  questions: ResultatQuestionDto[] | null;
  commentaires: { id: string; texte: string }[] | null;
}

export interface ResultatsDto {
  enquete: EnqueteDto;
  cours: ResultatCoursDto[];
}

export interface CoursAEvaluerDto {
  ecCode: string;
  ecIntitule: string;
  enseignantId: string;
  enseignant: string;
  fait: boolean;
}

export interface MonEnqueteDto {
  id: string;
  titre: string;
  fin: string;
  minimum: number;
  commentaires: boolean;
  questions: string[];
  cours: CoursAEvaluerDto[];
}

export interface AvisDto {
  ecCode: string;
  enseignant: string;
  notes: number[];
  commentaire: string | null;
}

export function portee(e: EnqueteDto): string {
  return `${e.formation ?? 'Toutes les formations'}, ${e.semestre ? (e.semestre === 1 ? 'premier semestre' : 'second semestre') : "toute l'année"}`;
}

/** Une question par ligne ; les lignes vides ne comptent pas. */
export function questions(texte: string): string[] {
  return texte.split('\n').map((q) => q.trim()).filter((q) => q);
}
