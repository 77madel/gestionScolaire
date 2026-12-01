import { StatutAnneeScolaire } from './enums';

export interface AnneeScolaireDto {
  id: string;
  libelle: string;
  dateDebut: string; // ISO (yyyy-MM-dd)
  dateFin: string;
  statut: StatutAnneeScolaire;
}
