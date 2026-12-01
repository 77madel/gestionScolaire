export interface PeriodeDto {
  id: string;
  libelle: string;
  anneeScolaireId: string;
  dateDebut: string;
  dateFin: string;
  dateLimiteSaisieNotes: string;
  /** Période dont le bulletin sert de base à la proposition automatique de fin d'année - cf. INS-09. */
  periodeFinale: boolean;
}
