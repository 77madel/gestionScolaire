import { StatutJustification, TypeAbsence, TypeMotifAbsence } from './enums';

export interface AbsenceDto {
  id: string;
  eleveId: string | null;
  creneauId: string | null;
  date: string;
  type: TypeAbsence;
  statutJustification: StatutJustification | null;
  motif: string | null;
  typeMotif: TypeMotifAbsence | null;
  documentJustificatif: string | null;
  nomFichierJustificatif: string | null;
  saisiParId: string | null;
  dateSaisie: string;
  enseignantId: string | null;
  enseignantRemplacantId: string | null;
  nouvelleDate: string | null;
  nouvelHeureDebut: string | null;
  nouvelHeureFin: string | null;
  nouvelleSalleId: string | null;
}

/** Comparaison des absences/retards non justifiés d'un élève sur une période aux seuils d'alerte paramétrés - cf. ABS-05. */
export interface AlerteAssiduiteDto {
  absencesNonJustifiees: number;
  retardsNonJustifies: number;
  seuilAbsencesNonJustifiees: number;
  seuilRetardsNonJustifies: number;
  alerteAbsences: boolean;
  alerteRetards: boolean;
}

/** Une ligne de l'état récapitulatif d'assiduité d'un élève sur une période - cf. ABS-07. */
export interface LigneRecapitulatifAssiduiteDto {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  absencesJustifiees: number;
  absencesNonJustifiees: number;
  retardsJustifies: number;
  retardsNonJustifies: number;
  tauxAssiduite: number;
  alerteAbsences: boolean;
  alerteRetards: boolean;
}

/** Une ligne d'appel : un élève marqué absent ou en retard - cf. ABS-01. */
export interface AppelEntree {
  eleveId: string;
  type: TypeAbsence;
  motif?: string;
}

/** Appel d'une classe pour un créneau/date : seuls les absents/retards sont transmis - cf. ABS-01. */
export interface AppelPayload {
  classeId: string;
  creneauId: string;
  date: string;
  saisiParId: string;
  absents: AppelEntree[];
}
