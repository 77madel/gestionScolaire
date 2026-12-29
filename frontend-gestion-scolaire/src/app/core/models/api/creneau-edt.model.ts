import { JourSemaine } from './enums';

export interface CreneauEdtDto {
  id: string;
  classeId: string;
  matiereId: string;
  enseignantId: string;
  salleId: string;
  anneeScolaireId: string;
  jourSemaine: JourSemaine;
  heureDebut: string; // HH:mm:ss
  heureFin: string;
}
