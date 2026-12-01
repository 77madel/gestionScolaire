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

export interface ParametresGenerationEdt {
  jours: JourSemaine[];
  heureDebutMatin: string; // HH:mm
  heureFinMatin: string;
  heureDebutApresMidi?: string | null;
  heureFinApresMidi?: string | null;
  dureeCreneauMinutes: number;
}

export interface ResultatGenerationEdt {
  creneauxCrees: CreneauEdtDto[];
  avertissements: string[];
}
