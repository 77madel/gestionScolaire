/**
 * Une échéance (date limite + montant attendu) d'une tranche de scolarité, pour un niveau/année.
 * classeId null = échéancier par défaut du niveau ; renseigné = échéancier propre à cette classe,
 * qui remplace entièrement celui du niveau.
 */
export interface EcheanceScolariteDto {
  id: string;
  niveauId: string;
  classeId: string | null;
  anneeScolaireId: string;
  libelle: string;
  dateEcheance: string;
  montant: number;
  /** Toujours renvoyés par le backend, pour l'affichage. */
  niveauLibelle: string;
  classeNom: string | null;
}
