import { StatutDecision, TypeDecision } from './enums';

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
}
