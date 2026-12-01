import { StatutJustification, TypeAbsence } from './enums';

/** Ligne du journal d'absences de l'espace élève/parent - cf. EspaceEleveAbsenceController. */
export interface AbsenceEleveDto {
  id: string;
  date: string;
  matiereId: string | null;
  matiereLibelle: string | null;
  creneauLibelle: string | null;
  enseignantNomComplet: string | null;
  type: TypeAbsence;
  statutJustification: StatutJustification;
  motif: string | null;
  dateSaisie: string;
  justifiee: boolean;
}

/** Résumé de GET /api/espace-eleve/absences/resume. */
export interface ResumeAbsencesDto {
  total: number;
  justifiees: number;
  nonJustifiees: number;
  totalParMatiere: Record<string, number>;
}
