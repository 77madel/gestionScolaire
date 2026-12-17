/**
 * Montants attendus (frais d'inscription + scolarité annuelle) pour un niveau, sur une année
 * scolaire. classeId null = s'applique à tout le niveau ; renseigné = surcharge valable
 * uniquement pour cette classe précise (ex. section bilingue, option payante).
 */
export interface GrilleTarifaireDto {
  id: string;
  niveauId: string;
  classeId: string | null;
  anneeScolaireId: string;
  montantFraisInscription: number;
  montantScolariteAnnuelle: number;
  /** Toujours renvoyés par le backend, pour l'affichage. */
  niveauLibelle: string;
  classeNom: string | null;
}
