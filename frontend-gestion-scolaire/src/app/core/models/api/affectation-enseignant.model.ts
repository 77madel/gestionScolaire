export interface AffectationEnseignantDto {
  id: string;
  enseignantId: string;
  classeId: string;
  matiereId: string;
  anneeScolaireId: string;
  volumeHoraire: number;
  /** Le même pour les classes réunies dans un seul cours. */
  codeRegroupement: string | null;
}
