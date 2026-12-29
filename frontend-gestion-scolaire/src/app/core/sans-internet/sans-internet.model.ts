import { TypeFrais } from '../frais/frais.model';
import { RessemblanceDto } from '../models/api/eleve.model';
import { DemandePreinscriptionDto } from '../models/api/preinscription.model';

// --- Notes ---

export interface EleveFeuilleDto { id: string; matricule: string; nom: string; prenom: string }
export interface ClasseFeuilleDto { id: string; nom: string; eleves: EleveFeuilleDto[] }

export interface FeuilleDto {
  id: string;
  classeId: string;
  matiereId: string;
  matiere: string;
  periodeId: string;
  periode: string;
  type: string;
  date: string;
  bareme: number;
  coefficient: number;
  limite: string | null;
  ouverte: boolean;
  /** Par élève. */
  notes: Record<string, number>;
}

export interface FeuillesDto { classes: ClasseFeuilleDto[]; feuilles: FeuilleDto[] }
/** avant : la note vue au moment d'écrire. */
export interface NoteSaisieDto { eleveId: string; avant: number | null; valeur: number | null }
/** motif : la note ne peut pas entrer, même en remplaçant l'autre. */
export interface ConflitNoteDto { eleveId: string; actuelle: number | null; par: string | null; le: string | null; motif: string | null }
export interface FeuilleEnregistreeDto { feuille: FeuilleDto; conflits: ConflitNoteDto[] }

// --- Caisse ---

export interface EleveCaisseDto { id: string; matricule: string; nom: string; prenom: string; classe: string; reste: number; sansTarif: boolean; enAttente: boolean }

export interface PreparationCaisseDto {
  ouverte: boolean;
  serie: string | null;
  dernier: number;
  ecole: string;
  adresse: string | null;
  telephone: string | null;
  anneeScolaireId: string | null;
  annee: string | null;
  eleves: EleveCaisseDto[];
}

export interface RecuEnvoyeDto {
  id: string;
  appareil: string;
  numero: number;
  eleveId: string | null;
  /** Fiche saisie sans internet, quand le serveur ne connaît pas encore l'élève. */
  inscriptionAttendue: string | null;
  eleveNom: string;
  anneeScolaireId: string;
  type: TypeFrais | null;
  montant: number;
  saisiLe: string;
}

export interface RecuSansInternetDto {
  id: string;
  numeroRecu: string;
  eleve: string;
  eleveId: string | null;
  montant: number;
  saisiLe: string;
  saisiParId: string;
  saisiPar: string;
  statut: 'A_VERIFIER' | 'ENREGISTRE' | 'ANNULE';
  motif: string | null;
  paiementId: string | null;
}

export interface PosteCaisseDto { id: string; serie: string; nom: string; dernier: number; manquants: number[] }
export interface SuiviCaisseDto { aVerifier: RecuSansInternetDto[]; postes: PosteCaisseDto[] }

// --- Inscriptions ---

export interface ClasseInscriptionDto { id: string; nom: string; niveauId: string; niveau: string }
export interface PreparationInscriptionDto { anneeScolaireId: string | null; annee: string | null; classes: ClasseInscriptionDto[] }
export interface FicheSaisieDto { id: string; saisiLe: string; classeId: string; eleveId: string | null; nouveau: boolean; fiche: DemandePreinscriptionDto }
export interface FicheEnregistreeDto { eleveId: string | null; inscriptionId: string | null; doublons: RessemblanceDto[] }
