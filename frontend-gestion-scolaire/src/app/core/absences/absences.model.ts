import { StatutJustification, TypeAbsence, TypeMotifAbsence } from '../models/api/enums';

export type TypeJourNonTravaille = 'FERIE' | 'CONGE' | 'FETE_MOBILE' | 'FERMETURE';
export const JOURS_NON_TRAVAILLES: Record<TypeJourNonTravaille, string> = { FERIE: 'Jour férié', CONGE: 'Congé', FETE_MOBILE: 'Fête dont la date change', FERMETURE: 'Fermeture de l’école' };
export const MOTIFS_ABSENCE: Record<TypeMotifAbsence, string> = { MALADIE: 'Maladie', AUTORISATION: 'Autorisation', FAMILIAL: 'Événement familial', SANS_MOTIF: 'Sans motif' };

export interface JourNonTravailleDto { id: string | null; debut: string; fin: string; type: TypeJourNonTravaille; libelle: string }

export type DemiJournee = 'MATIN' | 'APRES_MIDI';

export interface MarqueDto { eleveId: string; type: TypeAbsence; minutes: number | null; motif: string | null }
export interface AppelFaitDto { version: number; faitLe: string; faitPar: string | null; marques: MarqueDto[] }

export interface CoursAppelDto {
  classeId: string;
  classe: string;
  /** Vide : appel de la demi-journée. */
  creneauId: string | null;
  date: string;
  demiJournee: DemiJournee;
  debut: string;
  fin: string;
  matiere: string;
  enseignant: string;
  salle: string;
  appel: AppelFaitDto | null;
}

export interface EleveAppelDto { id: string; nom: string; prenom: string }
export interface AppelsDto { cours: CoursAppelDto[]; classes: { classeId: string; eleves: EleveAppelDto[] }[]; fermes: JourNonTravailleDto[] }

export interface AppelSaisiDto {
  classeId: string;
  creneauId: string | null;
  date: string;
  demiJournee: DemiJournee;
  marques: MarqueDto[];
  version: number;
  saisiLe: string;
  remplacer: boolean;
}
export interface ResultatAppelDto { conflit: boolean; appel: AppelFaitDto }

/** Un appel gardé sur l'appareil. autre : quelqu'un a fait ce même appel autrement. */
export interface AppelLocal { cours: CoursAppelDto; eleves: EleveAppelDto[]; marques: MarqueDto[]; version: number; saisiLe: string; autre: AppelFaitDto | null; refus: string | null }

export interface AbsentDto { eleveId: string; eleve: string; classe: string; absences: number; retards: number; statut: StatutJustification; detail: string }
export interface JourneeDto { date: string; ferme: string | null; cours: CoursAppelDto[]; absents: AbsentDto[]; messagesEnAttente: number }

export interface JustificatifDto {
  absenceId: string;
  eleveId: string;
  eleve: string;
  date: string;
  cours: number;
  typeMotif: TypeMotifAbsence | null;
  motif: string | null;
  fichier: boolean;
  recuLe: string | null;
}
export interface MessageAValiderDto { id: string; eleve: string; responsable: string; date: string; contenu: string }
export interface SeuilAtteintDto { eleveId: string; eleve: string; classe: string; absences: number; retards: number }
export interface RisqueDto { eleveId: string; eleve: string; classe: string; raison: string }
export interface AbsencesATraiterDto {
  justificatifs: JustificatifDto[];
  messages: MessageAValiderDto[];
  debutPeriode: string | null;
  finPeriode: string | null;
  seuils: SeuilAtteintDto[];
  risques: RisqueDto[];
}

export interface ReglageAbsenceDto {
  messagesActifs: boolean;
  messagesRetard: boolean;
  delaiCorrection: number;
  rappelsActifs: boolean;
  rappelMinutes: number;
  signalementMinutes: number;
  demiJourneeCycle1: boolean;
  decrochageAbsences: number;
  decrochageBaisse: number;
}

/** Le même appel, qu'il vienne du serveur ou de l'appareil. */
export const cleAppel = (c: Pick<CoursAppelDto, 'classeId' | 'creneauId' | 'date' | 'demiJournee'>): string => (c.creneauId ? `${c.creneauId}/${c.date}` : `${c.classeId}/${c.date}/${c.demiJournee}`);

/** « 2 absents, 1 retard » ou « Tous présents ». */
export function resumeAppel(marques: MarqueDto[]): string {
  const absents = marques.filter((m) => m.type === TypeAbsence.ABSENCE).length, retards = marques.length - absents;
  const mots = [absents ? `${absents} absent${absents > 1 ? 's' : ''}` : '', retards ? `${retards} en retard` : ''].filter(Boolean);
  return mots.join(', ') || 'Tous présents';
}
