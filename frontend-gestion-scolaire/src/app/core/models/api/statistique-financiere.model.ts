/** Détail des recettes/montant dû pour un niveau - cf. StatistiqueFinanciereDto. */
export interface RecetteNiveauDto {
  niveauLibelle: string;
  totalDu: number;
  totalRecette: number;
  resteAPercevoir: number;
}

/** Total reçu pour une année scolaire - comparaison avec les années précédentes. */
export interface RecetteAnneeDto {
  anneeLibelle: string;
  totalRecette: number;
}

/**
 * Chiffre d'affaires et recouvrement d'une année scolaire : total reçu (ventilé par type),
 * montant total attendu, reste à percevoir, détail par niveau et comparaison avec les années
 * précédentes.
 */
export interface StatistiqueFinanciereDto {
  anneeScolaireId: string;
  anneeLibelle: string;
  totalRecetteInscription: number;
  totalRecetteScolarite: number;
  /** Chiffre d'affaires global de l'année (tous types de paiement confondus). */
  totalRecette: number;
  /** Montant total attendu sur l'année, pour tous les élèves actuellement inscrits. */
  totalDu: number;
  resteAPercevoir: number;
  pourcentageRecouvrement: number;
  recettesParNiveau: RecetteNiveauDto[];
  historiqueAnnees: RecetteAnneeDto[];
}
