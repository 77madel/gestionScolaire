export type TypeFait = 'INCIDENT' | 'FELICITATION';
export type StatutFait = 'A_EXAMINER' | 'TRAITE' | 'CLASSE';
export type TypeSanction = 'AVERTISSEMENT' | 'RETENUE' | 'EXCLUSION_TEMPORAIRE' | 'CONSEIL_DISCIPLINE';
export type TypeBillet = 'ENTREE' | 'SORTIE' | 'RETARD';
export type StatutSignalement = 'RECU' | 'EN_COURS' | 'CLOS';

export const TYPES_FAIT: Record<TypeFait, { libelle: string; couleur: string }> = { INCIDENT: { libelle: 'Incident', couleur: 'rouge' }, FELICITATION: { libelle: 'Félicitation', couleur: 'vert' } };
export const STATUTS_FAIT: Record<StatutFait, { libelle: string; couleur: string }> = {
  A_EXAMINER: { libelle: 'À examiner', couleur: 'orange' }, TRAITE: { libelle: 'Confirmé', couleur: 'bleu' }, CLASSE: { libelle: 'Sans suite', couleur: 'gris' },
};
export const TYPES_SANCTION: Record<TypeSanction, string> = { AVERTISSEMENT: 'Avertissement', RETENUE: 'Retenue', EXCLUSION_TEMPORAIRE: 'Exclusion temporaire', CONSEIL_DISCIPLINE: 'Conseil de discipline' };
export const TYPES_BILLET: Record<TypeBillet, string> = { ENTREE: 'Entrée', SORTIE: 'Sortie', RETARD: 'Retard' };
export const STATUTS_SIGNALEMENT: Record<StatutSignalement, { libelle: string; couleur: string }> = {
  RECU: { libelle: 'Nouveau', couleur: 'rouge' }, EN_COURS: { libelle: 'Suivi en cours', couleur: 'orange' }, CLOS: { libelle: 'Terminé', couleur: 'vert' },
};

/** refus : la carte n'est plus valable, rien n'est noté. */
export interface EntreeLueDto {
  eleveId: string;
  nom: string;
  prenom: string;
  photo: boolean;
  classe: string | null;
  refus: string | null;
  deja: boolean;
  heure: string | null;
  premierCours: string | null;
  retard: number;
}
export interface EntreeDto { eleveId: string; eleve: string; classe: string | null; heure: string; retard: number }
export interface AbsentEntreDto { eleveId: string; eleve: string; classe: string | null; heure: string; cours: string }
export interface EntreesDto { entrees: EntreeDto[]; absents: AbsentEntreDto[]; attendus: number }

export interface LeconDto {
  id: string;
  classe: string;
  matiereId: string;
  matiere: string;
  enseignant: string;
  date: string;
  contenu: string;
  devoirs: string | null;
  devoirsPourLe: string | null;
  avancement: number | null;
}

export interface CoursCahierDto {
  classeId: string;
  classe: string;
  matiereId: string;
  matiere: string;
  date: string;
  /** Vide : le cahier n'est pas rempli pour ce cours. */
  lecon: LeconDto | null;
  dernier: number | null;
}

export interface LeconSaisieDto {
  classeId: string;
  matiereId: string;
  date: string;
  contenu: string;
  devoirs: string | null;
  devoirsPourLe: string | null;
  avancement: number | null;
}

export interface SuiviCahierDto {
  classeId: string;
  classe: string;
  niveauId: string;
  matiereId: string;
  matiere: string;
  enseignant: string;
  lecons: number;
  derniere: string | null;
  avancement: number | null;
  prevu: number;
}

export interface ProgressionDto {
  periodeId: string;
  periode: string;
  pourcentage: number | null;
}

export interface SanctionDto {
  id: string;
  type: TypeSanction;
  dateDebut: string;
  dateFin: string | null;
  detail: string | null;
  /** Vide : la direction doit encore la valider. */
  decideeLe: string | null;
  decideePar: string | null;
  familleInformeeLe: string | null;
}

export interface FaitDto {
  id: string;
  eleveId: string;
  eleve: string;
  classe: string | null;
  date: string;
  type: TypeFait;
  motif: string;
  description: string | null;
  statut: StatutFait;
  auteur: string | null;
  familleInformeeLe: string | null;
  sanctions: SanctionDto[];
}

export interface FaitSaisiDto {
  eleveId: string;
  date: string;
  type: TypeFait;
  motif: string;
  description: string | null;
  informer: boolean;
}

export interface SanctionSaisieDto {
  type: TypeSanction;
  dateDebut: string;
  dateFin: string | null;
  detail: string | null;
  informer: boolean;
}

export interface ConseilDisciplineDto {
  eleveId: string;
  eleve: string;
  classe: string;
  incidents: number;
  absences: number;
  sanctions: string[];
  raisons: string[];
}

export interface BilletDto {
  id: string;
  eleveId: string;
  eleve: string;
  classe: string | null;
  type: TypeBillet;
  dateHeure: string;
  motif: string | null;
  emisPar: string | null;
}

export interface AccueilSignalementDto {
  /** Vide : l'école n'a désigné personne. */
  personne: string | null;
  telephone: string | null;
  destinataire: boolean;
}

export interface SignalementDto {
  id: string;
  recuLe: string;
  contenu: string;
  suivi: string | null;
  statut: StatutSignalement;
}

export interface PretManuelDto {
  id: string;
  eleveId: string;
  eleve: string;
  classe: string | null;
  titre: string;
  numero: string;
  datePret: string;
  retourPrevu: string | null;
  dateRetour: string | null;
  etatRetour: string | null;
  enRetard: boolean;
}

export interface PretManuelSaisiDto {
  titre: string;
  retourPrevu: string | null;
  exemplaires: { eleveId: string; numero: string }[];
}

export interface ReglageVieScolaireDto {
  referentId: string | null;
  incidentsConseil: number;
  sanctionsParDirection: boolean;
  alerteContratJours: number;
  personnel: { id: string; nom: string }[];
}

export interface VieScolaireFamilleDto {
  faits: FaitDto[];
  billets: BilletDto[];
  manuels: PretManuelDto[];
}
