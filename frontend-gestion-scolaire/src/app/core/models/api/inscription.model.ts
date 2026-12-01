import { StatutDossier, TypeInscription } from './enums';

export interface InscriptionDto {
  id: string;
  eleveId: string;
  classeId: string;
  anneeScolaireId: string;
  type: TypeInscription;
  dateInscription: string;
  statut: StatutDossier;
  piecesJustificatives: string | null;
  fraisPayes: boolean | null;
  motifStatut: string | null;
}
