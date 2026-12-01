export interface ClasseDto {
  id: string;
  niveauId: string;
  anneeScolaireId: string;
  nom: string;
  effectifMax: number;
  professeurPrincipalId: string | null;
  /** Filière/série de la classe (ex. Scientifique, Littéraire) ; null pour les niveaux sans filière - cf. CLS-04. */
  filiereId: string | null;
}
