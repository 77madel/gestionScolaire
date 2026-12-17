export enum CategorieDepense {
  SALAIRE = 'SALAIRE',
  FACTURE = 'FACTURE',
  FOURNITURE = 'FOURNITURE',
  ENTRETIEN = 'ENTRETIEN',
  AUTRE = 'AUTRE',
}

/** Une dépense de l'établissement (salaire, facture, fourniture, entretien...). */
export interface DepenseDto {
  id: string;
  anneeScolaireId: string;
  categorie: CategorieDepense;
  libelle: string;
  montant: number;
  dateDepense: string;
  beneficiaire: string | null;
  /** Toujours renvoyé par le backend, jamais envoyé par le client (cf. uploaderJustificatif). */
  nomFichierJustificatif: string | null;
}

/** Total des dépenses d'une catégorie donnée - cf. StatistiqueDepenseDto. */
export interface RepartitionCategorieDepenseDto {
  categorie: CategorieDepense;
  total: number;
}

/** Total des dépenses d'une année scolaire, ventilé par catégorie. */
export interface StatistiqueDepenseDto {
  anneeScolaireId: string;
  totalDepenses: number;
  repartitionParCategorie: RepartitionCategorieDepenseDto[];
}
