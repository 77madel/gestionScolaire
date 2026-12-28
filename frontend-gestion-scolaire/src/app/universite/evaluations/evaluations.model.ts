/** Miroir de com.gestionscolaire.universite.web.EvaluationDtos (backend). */
export type TypeEpreuve = 'DEVOIR' | 'INTERROGATION' | 'TP' | 'EXPOSE' | 'PROJET' | 'EXAMEN' | 'REMPLACEMENT' | 'RATTRAPAGE';
export type EtatNote = 'NOTE' | 'ABSENT' | 'ABSENT_JUSTIFIE' | 'NON_REMISE';
export type StatutControle = 'SAISIE' | 'TRANSMIS' | 'VERROUILLE';
export type StatutCorrection = 'DEMANDEE' | 'ACCEPTEE' | 'REFUSEE';
export type EtatUe = 'INCOMPLETE' | 'NON_VALIDEE' | 'VALIDEE' | 'COMPENSEE' | 'RECONNUE';
export type EtatEc = 'INCOMPLET' | 'A_REMPLACER' | 'REUSSI' | 'NON_REUSSI' | 'ELIMINATOIRE';

export interface ReglesEvaluationDto {
  creditsParSemestre: number;
  poidsControleContinu: number;
  poidsExamen: number;
  seuilValidation: number;
  noteEliminatoire: number | null;
  compensationDansUe: boolean;
  compensationEntreUe: boolean;
  moyenneUeMinimum: number | null;
  absenceJustifiee: 'A_REMPLACER' | 'NEUTRALISEE';
  ecConserves: boolean;
  rattrapageRemplace: 'EXAMEN' | 'MOYENNE_EC';
  noteRetenue: 'MEILLEURE' | 'DERNIERE';
  /** Crédits qui peuvent manquer à un étudiant admis à passer quand même ; 0 : aucun. */
  creditsDetteMax: number;
  /** Un prérequis non acquis bloque l'inscription ; sinon, il est seulement signalé. */
  prerequisBloquants: boolean;
  arrondi: 'CENTIEME' | 'DIXIEME' | 'QUART' | 'DEMI';
}

export interface ReglageEvaluationDto {
  regles: ReglesEvaluationDto;
  delaiSaisieJours: number;
  saisieParPersonnel: boolean;
  /** Points sur 20 au-delà desquels l'écart entre deux correcteurs est signalé. */
  ecartCorrecteurs: number;
}

export interface CoursNotesDto {
  anneeId: string;
  annee: string;
  ecId: string;
  code: string;
  intitule: string;
  ue: string;
  formation: string;
  semestre: number;
  groupes: string[];
  enseignants: string[];
  etudiants: number;
  epreuves: number;
  remplies: number;
  attendues: number;
  limite: string | null;
  enRetard: boolean;
  session1: StatutControle;
  session2: StatutControle;
  /** Ce qui empêche de transmettre la première session. */
  manques: string[];
}

export interface EpreuveDto {
  id: string;
  type: TypeEpreuve;
  intitule: string;
  date: string;
  poids: number | null;
  bareme: number;
  remplaceId: string | null;
  passee: boolean;
  remplies: number;
  etudiants: number;
  doubleCorrection: boolean;
}

export interface EpreuveSaisie {
  id?: string;
  type: TypeEpreuve;
  intitule: string;
  date: string;
  poids: number | null;
  bareme: number;
  remplaceId: string | null;
}

export interface SessionDto {
  statut: StatutControle;
  manques: string[];
  transmisPar: string | null;
  transmisLe: string | null;
  verrouillePar: string | null;
  verrouilleLe: string | null;
  motifRenvoi: string | null;
}

export interface DatesDto {
  debut: string | null;
  fin: string | null;
}

export interface CoursDetailDto {
  cours: CoursNotesDto;
  poidsControleContinu: number;
  epreuves: EpreuveDto[];
  session1: SessionDto;
  session2: SessionDto;
  cours1: DatesDto;
  examens: DatesDto;
  rattrapages: DatesDto;
  /** Absent tant que la première session de l'UE n'est pas verrouillée. */
  aRattraper: number | null;
  modifiable: boolean;
  peutSaisir: boolean;
  peutVerrouiller: boolean;
}

export interface LigneNoteDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  groupes: string[];
  etat: EtatNote | null;
  valeur: number | null;
  version: number;
  justificatif: boolean;
  correction: boolean;
}

export interface FeuilleNotesDto {
  cours: CoursNotesDto;
  epreuve: EpreuveDto;
  statut: StatutControle;
  saisissable: boolean;
  raison: string | null;
  /** Les lignes portent un numéro de copie dans « matricule », sans aucun nom. */
  anonyme: boolean;
  lignes: LigneNoteDto[];
  corrections: CorrectionDto[];
}

export interface NoteSaisie {
  inscriptionId: string;
  etat: EtatNote | null;
  valeur: number | null;
  version: number;
}

export interface NotesEnregistreesDto {
  lignes: LigneNoteDto[];
  refus: { inscriptionId: string; message: string }[];
}

export interface ImportNotesDto {
  nouvelles: number;
  modifiees: number;
  identiques: number;
  vides: number;
  enregistre: boolean;
  anomalies: { ligne: number; matricule: string | null; message: string }[];
}

export interface CorrectionDto {
  id: string;
  evaluationId: string;
  epreuve: string;
  cours: string;
  matricule: string;
  etudiant: string;
  bareme: number;
  ancienEtat: EtatNote | null;
  ancienneValeur: number | null;
  nouvelEtat: EtatNote;
  nouvelleValeur: number | null;
  motif: string;
  statut: StatutCorrection;
  demandeePar: string | null;
  demandeeLe: string;
  decideePar: string | null;
  decideeLe: string | null;
  decisionMotif: string | null;
  decidable: boolean;
}

export interface ResultatEcDto {
  ecId: string;
  code: string;
  intitule: string;
  coefficient: number;
  moyenne: number | null;
  etat: EtatEc;
  aRepasser: boolean;
}

export interface ResultatUeDto {
  ueId: string;
  code: string;
  intitule: string;
  credits: number;
  moyenne: number | null;
  etat: EtatUe;
  ecs: ResultatEcDto[];
}

export interface ResultatDto {
  moyenne: number | null;
  creditsAcquis: number;
  credits: number;
  complet: boolean;
  ues: ResultatUeDto[];
}

export interface ResultatEtudiantDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  session1: ResultatDto;
  session2: ResultatDto | null;
}

export interface ResultatsSemestreDto {
  ecsNonVerrouilles: string[];
  etudiants: ResultatEtudiantDto[];
}

export interface MonEpreuveDto {
  cours: string;
  ue: string;
  semestre: number;
  type: TypeEpreuve;
  intitule: string;
  date: string;
  part: number | null;
  /** Présents une fois la convocation envoyée. */
  debut: string | null;
  fin: string | null;
  salle: string | null;
  place: number | null;
}

export const TYPES_EPREUVE: Record<TypeEpreuve, string> = {
  DEVOIR: 'Devoir',
  INTERROGATION: 'Interrogation',
  TP: 'TP noté',
  EXPOSE: 'Exposé',
  PROJET: 'Projet',
  EXAMEN: 'Examen',
  REMPLACEMENT: 'Remplacement',
  RATTRAPAGE: 'Rattrapage',
};

export const ETATS_NOTE: { valeur: EtatNote; libelle: string }[] = [
  { valeur: 'NOTE', libelle: 'Noté' },
  { valeur: 'ABSENT', libelle: 'Absent' },
  { valeur: 'ABSENT_JUSTIFIE', libelle: 'Absent, justifié' },
  { valeur: 'NON_REMISE', libelle: 'Copie non remise' },
];

export const STATUTS_CONTROLE: Record<StatutControle, { libelle: string; badge: string }> = {
  SAISIE: { libelle: 'Saisie en cours', badge: 'badge-statut badge-statut--gris' },
  TRANSMIS: { libelle: 'À contrôler', badge: 'badge-statut badge-statut--orange' },
  VERROUILLE: { libelle: 'Verrouillé', badge: 'badge-statut badge-statut--vert' },
};

export const ETATS_UE: Record<EtatUe, { libelle: string; badge: string }> = {
  VALIDEE: { libelle: 'Validée', badge: 'badge-statut badge-statut--vert' },
  COMPENSEE: { libelle: 'Compensée', badge: 'badge-statut badge-statut--bleu' },
  RECONNUE: { libelle: 'Reconnue', badge: 'badge-statut badge-statut--vert' },
  NON_VALIDEE: { libelle: 'Rattrapage', badge: 'badge-statut badge-statut--rouge' },
  INCOMPLETE: { libelle: 'Notes en attente', badge: 'badge-statut badge-statut--gris' },
};

export const ETATS_EC: Record<EtatEc, string> = {
  INCOMPLET: 'notes en attente',
  A_REMPLACER: 'absence justifiée à remplacer',
  REUSSI: '',
  NON_REUSSI: '',
  ELIMINATOIRE: 'sous la note éliminatoire',
};

export const STATUTS_CORRECTION: Record<StatutCorrection, { libelle: string; badge: string }> = {
  DEMANDEE: { libelle: 'À décider', badge: 'badge-statut badge-statut--orange' },
  ACCEPTEE: { libelle: 'Acceptée', badge: 'badge-statut badge-statut--vert' },
  REFUSEE: { libelle: 'Refusée', badge: 'badge-statut badge-statut--rouge' },
};

export function estControleContinu(type: TypeEpreuve): boolean {
  return !['EXAMEN', 'REMPLACEMENT', 'RATTRAPAGE'].includes(type);
}

/** 12.5 devient « 12,5 ». */
export function virgule(n: number | null): string {
  return n === null ? '' : String(n).replace('.', ',');
}

export function decrireNote(etat: EtatNote | null, valeur: number | null): string {
  if (!etat) return 'vide';
  return etat === 'NOTE' ? virgule(valeur) : (ETATS_NOTE.find((e) => e.valeur === etat)?.libelle.toLowerCase() ?? '');
}

/** Lit ce qui est tapé dans une case : null si elle est vide, un message si la valeur est impossible (PR-16). */
export function lireNote(texte: string, bareme: number): { valeur: number | null; erreur: string } {
  const propre = texte.trim().replace(',', '.');
  if (!propre) return { valeur: null, erreur: '' };
  if (!/^-?\d+(\.\d+)?$/.test(propre)) return { valeur: null, erreur: 'Tapez un nombre.' };
  const valeur = Number(propre);
  if (valeur < 0 || valeur > bareme) return { valeur: null, erreur: `Entre 0 et ${virgule(bareme)}.` };
  if (/\.\d{3,}$/.test(propre)) return { valeur: null, erreur: 'Deux chiffres au plus après la virgule.' };
  return { valeur, erreur: '' };
}

/** Une copie notée deux fois. Les deux notes n'arrivent que quand elles existent toutes les deux. */
export interface CopieDoubleDto {
  reference: string;
  nom: string;
  etat: EtatNote | null;
  premiere: number | null;
  seconde: number | null;
  ecart: number | null;
  ecartFort: boolean;
  moyenne: number | null;
  finale: number | null;
  manque: string | null;
}

export interface DoubleCorrectionDto {
  evaluationId: string;
  anneeId: string;
  ecId: string;
  cours: string;
  epreuve: string;
  date: string;
  bareme: number;
  anonyme: boolean;
  correcteurId: string | null;
  correcteur: string | null;
  enseignants: { id: string; nom: string; matricule: string }[];
  ecartMax: number;
  modifiable: boolean;
  copies: CopieDoubleDto[];
}

export interface SecondeEpreuveDto {
  evaluationId: string;
  cours: string;
  epreuve: string;
  annee: string;
  date: string;
  bareme: number;
  remplies: number;
  copies: number;
}

export interface SecondeFeuilleDto {
  epreuve: SecondeEpreuveDto;
  raison: string | null;
  copies: { reference: string; nom: string; valeur: number | null; harmonisee: boolean }[];
}

export interface NoteCopie {
  reference: string;
  valeur: number | null;
}
