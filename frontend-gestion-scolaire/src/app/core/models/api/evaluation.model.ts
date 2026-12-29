import { TypeEvaluation } from './enums';

export interface EvaluationDto {
  id: string;
  matiereId: string;
  classeId: string;
  enseignantId: string;
  periodeId: string;
  typeEvaluation: TypeEvaluation;
  date: string;
  bareme: number;
  /** Poids de cette évaluation dans la moyenne de matière (une composition compte plus qu'un devoir). */
  coefficient: number;
  /** Dérogation exceptionnelle de date limite de saisie accordée par la direction (null = aucune) - cf. NOT-05. */
  dateLimiteDerogation: string | null;
  /** Pour distinguer deux devoirs de la même matière. */
  libelle?: string | null;
}
