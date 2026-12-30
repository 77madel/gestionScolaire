import { TypePieceJustificative } from '../models/api/enums';

export type TypeSessionExamen = 'DEF' | 'BAC' | 'CAP' | 'BT' | 'BLANC' | 'COMPOSITION';
export type StatutDossierExamen = 'A_VERIFIER' | 'ANOMALIE' | 'COMPLET' | 'TRANSMIS';
export type ResultatExamen = 'ADMIS' | 'AJOURNE' | 'ABSENT';
export type ChampExamen =
  | 'NUMERO' | 'NOM' | 'PRENOM' | 'NOM_COMPLET' | 'SEXE' | 'DATE_NAISSANCE' | 'LIEU_NAISSANCE' | 'NATIONALITE' | 'NINA' | 'MATRICULE' | 'MATRICULE_OFFICIEL' | 'NOM_PERE' | 'NOM_MERE' | 'COMMUNE' | 'ECOLE' | 'CLASSE' | 'SERIE'
  | 'CENTRE' | 'NUMERO_PLACE' | 'TEXTE';

export const EXAMENS: Record<TypeSessionExamen, string> = { DEF: 'DEF', BAC: 'Baccalauréat', CAP: 'CAP', BT: 'BT', BLANC: 'Examen blanc', COMPOSITION: 'Compositions' };
/** Vrai pour un examen de l'État : l'école envoie des dossiers et reçoit les résultats. */
export const estNational = (type: TypeSessionExamen): boolean => type !== 'BLANC' && type !== 'COMPOSITION';
export const STATUTS_DOSSIER_EXAMEN: Record<StatutDossierExamen, { libelle: string; couleur: string }> = {
  ANOMALIE: { libelle: 'À corriger', couleur: 'rouge' }, A_VERIFIER: { libelle: 'Identité à comparer', couleur: 'orange' }, COMPLET: { libelle: 'Complet', couleur: 'vert' }, TRANSMIS: { libelle: 'Envoyé', couleur: 'bleu' },
};
export const RESULTATS_EXAMEN: Record<ResultatExamen, { libelle: string; couleur: string }> = {
  ADMIS: { libelle: 'Admis', couleur: 'vert' }, AJOURNE: { libelle: 'Ajourné', couleur: 'rouge' }, ABSENT: { libelle: 'Absent', couleur: 'gris' },
};
export const CHAMPS_EXAMEN: Record<ChampExamen, string> = {
  NUMERO: "Numéro d'ordre", NOM: 'Nom', PRENOM: 'Prénom', NOM_COMPLET: 'Prénom et nom', SEXE: 'Sexe', DATE_NAISSANCE: 'Date de naissance', LIEU_NAISSANCE: 'Lieu de naissance', NATIONALITE: 'Nationalité', NINA: 'NINA', MATRICULE: "Matricule de l'école",
  MATRICULE_OFFICIEL: 'Matricule officiel', NOM_PERE: 'Nom du père', NOM_MERE: 'Nom de la mère', COMMUNE: 'Commune', ECOLE: 'École', CLASSE: 'Classe', SERIE: 'Série', CENTRE: "Centre d'examen", NUMERO_PLACE: 'Numéro de place',
  TEXTE: 'Texte fixe, ou case vide',
};

export interface ClasseExamenDto { id: string; nom: string; niveauId: string; niveau: string; filiereId: string | null; filiere: string | null; examen: TypeSessionExamen | null }
export interface EnseignantExamenDto { id: string; nom: string }
export interface ChoixSessionDto { types: TypeSessionExamen[]; classes: ClasseExamenDto[]; enseignants: EnseignantExamenDto[] }

export interface SessionSaisieDto {
  anneeScolaireId: string;
  type: TypeSessionExamen;
  libelle: string;
  dateDebut: string | null;
  dateFin: string | null;
  dateLimiteDossiers: string | null;
  centre: string | null;
  classes: string[];
}

export interface SessionExamenDto extends Omit<SessionSaisieDto, 'anneeScolaireId'> { id: string; candidats: number; publieeLe: string | null; anonymatLeveLe: string | null }

export interface CandidatDto {
  id: string;
  eleveId: string;
  matricule: string;
  matriculeOfficiel: string | null;
  nom: string;
  prenom: string;
  dateNaissance: string;
  lieuNaissance: string | null;
  sexe: string;
  classeId: string;
  classe: string;
  filiereId: string | null;
  filiere: string | null;
  centre: string | null;
  numeroPlace: string | null;
  statut: StatutDossierExamen;
  anomalies: string[];
  aComparer: boolean;
  remarque: string | null;
  transmisLe: string | null;
  resultat: ResultatExamen | null;
  mention: string | null;
}

export interface CandidatsDto { session: SessionExamenDto; candidats: CandidatDto[]; nouveaux: number }
export interface CandidatSaisieDto { filiereId: string | null; centre: string | null; numeroPlace: string | null; remarque: string | null }
export interface ColonneExamenDto { champ: ChampExamen; titre: string; texte: string | null }
export interface ModeleExamenDto { titre: string; pieces: TypePieceJustificative[]; photo: boolean; parents: boolean; matriculeOfficiel: boolean; colonnes: ColonneExamenDto[] }

export interface SurveillantDto { salleId: string; enseignantId: string; nom?: string }
export interface SalleEpreuveDto { salleId: string; salle: string; candidats: number; surveillants: SurveillantDto[] }

export interface EpreuveSaisieDto {
  matiereId: string;
  niveauId: string | null;
  filiereId: string | null;
  jour: string;
  heureDebut: string;
  heureFin: string;
  coefficient: number;
  bareme: number;
  correcteurId: string | null;
}

export interface EpreuveDto extends EpreuveSaisieDto { id: string; matiere: string; pour: string; correcteur: string | null; candidats: number; notes: number; notesRenduesLe: string | null; salles: SalleEpreuveDto[] }
export interface ProgrammeDto { session: SessionExamenDto; epreuves: EpreuveDto[]; places: number; candidats: number; conflits: string[]; manques: string[] }

export interface CopieExamenDto { code: string; valeur: number | null; absent: boolean }
export interface CopiesDto { epreuveId: string; session: string; matiere: string; bareme: number; rendueLe: string | null; copies: CopieExamenDto[] }
export interface MaSurveillanceDto { session: string; matiere: string; jour: string; heureDebut: string; heureFin: string; salle: string }
export interface MaCorrectionDto { epreuveId: string; session: string; matiere: string; jour: string; copies: number; notees: number; rendueLe: string | null }
export interface MesExamensDto { surveillances: MaSurveillanceDto[]; corrections: MaCorrectionDto[] }

export interface StatMatiereDto { epreuveId: string; matiere: string; pour: string; bareme: number; presents: number; absents: number; moyenne: number | null; min: number | null; max: number | null; reussite: number | null }
export interface LigneResultatDto { eleveId: string; matricule: string; eleve: string; classe: string; notes: (string | null)[]; moyenne: number | null; rang: number | null }
export interface ResultatsBlancDto { anonymatLeve: boolean; notesAttendues: number; notesSaisies: number; matieres: StatMatiereDto[]; candidats: LigneResultatDto[]; moyenne: number | null; reussite: number | null }

export interface ExamenFamilleDto {
  type: TypeSessionExamen;
  libelle: string;
  dateDebut: string | null;
  dateFin: string | null;
  centre: string | null;
  numeroPlace: string | null;
  salle: string | null;
  place: number | null;
  epreuves: { matiere: string; jour: string; heureDebut: string; heureFin: string; note: string | null }[];
  resultat: ResultatExamen | null;
  mention: string | null;
  moyenne: number | null;
  rang: number | null;
}
