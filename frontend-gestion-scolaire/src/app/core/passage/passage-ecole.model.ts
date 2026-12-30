import { StatutDecision, TypeDecision } from '../models/api/enums';
import { MotifSortie } from '../models/api/sortie-eleve.model';
import { ResultatExamen } from '../examens/examens-ecole.model';

export type PropositionFinAnnee = 'PASSAGE' | 'CAS_A_EXAMINER' | 'REDOUBLEMENT' | 'SORTIE';
export type AvisOrientation = 'EN_ATTENTE' | 'FAVORABLE' | 'RESERVE' | 'DEFAVORABLE';
export type SituationAncien = 'ETUDES' | 'FORMATION' | 'EMPLOI' | 'RECHERCHE' | 'AUTRE';

export const DECISIONS: Record<TypeDecision, string> = { PASSAGE: 'Passage', REDOUBLEMENT: 'Redoublement', SORTIE: "Quitte l'école", REORIENTATION: 'Réorientation', EXCLUSION: 'Exclusion' };
export const PROPOSITIONS: Record<PropositionFinAnnee, { libelle: string; couleur: string }> = {
  PASSAGE: { libelle: 'Passage', couleur: 'vert' }, CAS_A_EXAMINER: { libelle: 'Cas à examiner', couleur: 'orange' }, REDOUBLEMENT: { libelle: 'Redoublement', couleur: 'rouge' }, SORTIE: { libelle: 'Fin des études ici', couleur: 'bleu' },
};
export const AVIS: Record<AvisOrientation, string> = { EN_ATTENTE: 'Pas encore donné', FAVORABLE: 'Favorable', RESERVE: 'Réservé', DEFAVORABLE: 'Défavorable' };
export const SITUATIONS: Record<SituationAncien, string> = { ETUDES: 'Continue ses études', FORMATION: 'En formation', EMPLOI: 'Travaille', RECHERCHE: 'Cherche un travail', AUTRE: 'Autre' };

export interface DecisionLigneDto {
  id: string;
  eleveId: string;
  matricule: string;
  eleve: string;
  classeId: string;
  classe: string;
  bareme: number;
  moyenneAnnuelle: number | null;
  moyennes: (number | null)[];
  heuresAbsence: number | null;
  retards: number | null;
  conduite: number | null;
  incidents: number;
  redoublements: number;
  alerteRedoublements: boolean;
  examen: string | null;
  resultatExamen: ResultatExamen | null;
  proposition: PropositionFinAnnee | null;
  type: TypeDecision;
  motifSortie: MotifSortie | null;
  niveauId: string | null;
  niveau: string | null;
  filiereId: string | null;
  filiere: string | null;
  motif: string | null;
  familleEntendueLe: string | null;
  statut: StatutDecision;
  valideeLe: string | null;
  valideePar: string | null;
  voeux: string[];
}

export interface ClasseDecisionsDto { classeId: string; classe: string; eleves: number; enAttente: number; validees: number; sansProposition: number }
export interface ChoixConseilDto { niveauId: string | null; type: TypeDecision | null; filiereId: string | null; motif: string | null; familleEntendueLe: string | null; demandeFamille: boolean }
export interface BilanDto { faits: number; refus: { eleve: string; raison: string }[] }
export interface ReglagePassageDto { seuilPassage: number; seuilConseil: number; redoublementsMax: number; voeuxMax: number; voeuxJusquAu: string | null }

export interface VoeuDto { filiereId: string; filiere: string | null; avis: AvisOrientation | null }
export interface EleveOrientationDto {
  inscriptionId: string;
  matricule: string;
  eleve: string;
  moyenneAnnuelle: number | null;
  matieres: { matiere: string; moyenne: number }[];
  voeux: VoeuDto[];
  decision: TypeDecision | null;
  serieValidee: string | null;
}
export interface PlacesFiliereDto { filiereId: string; filiere: string; places: number; valides: number; premiersVoeux: number }
export interface ClasseOrientationDto { classeId: string; classe: string; niveauSuivant: string | null; bareme: number; voeuxMax: number; anneeDesPlaces: string | null; filieres: PlacesFiliereDto[]; eleves: EleveOrientationDto[] }
export interface VoeuxFamilleDto { ouvert: boolean; jusquAu: string; voeuxMax: number; niveauSuivant: string; filieres: VoeuDto[]; voeux: VoeuDto[] }

export interface RentreeDto {
  anneeId: string;
  annee: string;
  precedente: string | null;
  classes: number;
  decisionsEnAttente: number;
  sansDecision: number;
  aPreparer: number;
  dossiers: number;
  valides: number;
  aAnnoncer: number;
  annonceeLe: string | null;
}
export interface AnnonceRentreeDto { familles: number; cout: number; faite: boolean }

export interface AncienDto {
  eleveId: string;
  matricule: string;
  eleve: string;
  derniereClasse: string | null;
  derniereAnnee: string | null;
  motif: MotifSortie;
  sortiLe: string;
  accordLe: string | null;
  accordPar: string | null;
  situation: SituationAncien | null;
  details: string | null;
  telephone: string | null;
  email: string | null;
  majLe: string | null;
}
export interface SituationsDto { anciens: number; suivis: number; situations: Partial<Record<SituationAncien, number>> }
export interface SuiviSaisieDto { accordLe: string; accordPar: string; situation: SituationAncien; details: string | null; telephone: string | null; email: string | null }
