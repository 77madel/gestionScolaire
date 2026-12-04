import { StatutPaiement, TypePaiement } from './enums';

export interface PaiementScolariteDto {
  id: string;
  eleveId: string;
  anneeScolaireId: string;
  type: TypePaiement;
  montant: number;
  datePaiement: string;
  statut: StatutPaiement;
  numeroRecu: string | null;
}
