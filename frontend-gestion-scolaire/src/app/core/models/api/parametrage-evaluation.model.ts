import { TypeEvaluation } from './enums';

/** Barème/coefficient par défaut d'un type d'évaluation, paramétrés par niveau/matière - cf. NOT-02. */
export interface ParametrageEvaluationDto {
  id: string;
  niveauId: string;
  matiereId: string;
  typeEvaluation: TypeEvaluation;
  bareme: number;
  coefficient: number;
}
