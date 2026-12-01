/** Lettre d'avertissement pour absences répétées, archivée avec son PDF - cf. ABS-08. */
export interface LettreAvertissementDto {
  id: string;
  eleveId: string;
  classeId: string | null;
  dateDebut: string;
  dateFin: string;
  absencesNonJustifiees: number;
  retardsNonJustifies: number;
  contenu: string;
  saisiParId: string;
  dateGeneration: string;
}
