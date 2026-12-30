import { StatutDecision, TypeDecision } from './enums';
import { MotifSortie } from './sortie-eleve.model';

export interface DecisionFinAnneeDto {
  id: string;
  eleveId: string;
  anneeScolaireId: string;
  typeDecision: TypeDecision;
  niveauProposeId: string | null;
  niveauValideId: string | null;
  dateProposition: string | null;
  dateValidation: string | null;
  validateParId: string | null;
  statut: StatutDecision;
  /** Motif de la sortie proposée (DIPLOME après le BAC, ORIENTE_LYCEE après le DEF sans lycée). */
  motifSortie?: MotifSortie | null;
  /** Moyenne des trimestres suivis ; vide pour une classe d'examen. */
  moyenneAnnuelle: number | null;
  /** Moyenne juste sous le seuil : le conseil choisit. */
  aExaminer: boolean;
  /** Redoublement envisagé après deux redoublements. */
  alerteRedoublements: boolean;
}
