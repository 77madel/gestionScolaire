import { StatutCarte } from './enums';

export interface CarteEleveDto {
  id: string;
  eleveId: string;
  anneeScolaireId: string;
  numeroVersion: number;
  qrCodeValeur: string;
  dateEdition: string;
  dateValidite: string;
  fichierPdf: string | null;
  statut: StatutCarte;
}
