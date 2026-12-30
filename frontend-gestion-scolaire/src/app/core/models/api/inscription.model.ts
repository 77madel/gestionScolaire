import { RessemblanceDto } from './eleve.model';
import { StatutDossier, TypeInscription, TypePieceJustificative } from './enums';

export type OrigineInscription = 'FAMILLE' | 'ORIENTE_ETAT' | 'TRANSFERT' | 'REDOUBLANT' | 'CANDIDAT_LIBRE';
export type CanalSaisie = 'SECRETARIAT' | 'EN_LIGNE' | 'IMPORT';

export const ORIGINES_INSCRIPTION: Record<OrigineInscription, string> = {
  FAMILLE: 'Inscrit par la famille',
  ORIENTE_ETAT: "Orienté par l'État",
  TRANSFERT: "Vient d'une autre école",
  REDOUBLANT: 'Redoublant',
  CANDIDAT_LIBRE: 'Candidat libre',
};

export const TYPES_INSCRIPTION: Record<TypeInscription, string> = {
  NOUVELLE: 'Nouvelle inscription',
  REINSCRIPTION: 'Réinscription',
  REDOUBLEMENT: 'Redoublement',
};

export const STATUTS_DOSSIER: Record<StatutDossier, { libelle: string; badge: string }> = {
  EN_ATTENTE: { libelle: 'En attente', badge: 'badge-statut badge-statut--orange' },
  INCOMPLET: { libelle: 'Incomplet', badge: 'badge-statut badge-statut--bleu' },
  PROVISOIRE: { libelle: 'Accueil provisoire', badge: 'badge-statut badge-statut--bleu' },
  A_CORRIGER: { libelle: 'À corriger', badge: 'badge-statut badge-statut--orange' },
  VALIDE: { libelle: 'Validé', badge: 'badge-statut badge-statut--vert' },
  REJETE: { libelle: 'Refusé', badge: 'badge-statut badge-statut--rouge' },
  TRANSFERE: { libelle: 'Transféré', badge: 'badge-statut badge-statut--gris' },
  ABANDON: { libelle: 'Abandon', badge: 'badge-statut badge-statut--gris' },
};

/** L'élève suit les cours : appel, notes, frais et carte. */
export const estAdmis = (statut: StatutDossier): boolean => statut === StatutDossier.VALIDE || statut === StatutDossier.PROVISOIRE;

export interface InscriptionDto {
  id: string;
  eleveId: string;
  classeId: string;
  anneeScolaireId: string;
  type: TypeInscription;
  dateInscription: string;
  statut: StatutDossier;
  piecesJustificatives: string | null;
  fraisPayes: boolean | null;
  motifStatut: string | null;
  origine?: OrigineInscription;
  etablissementOrigine?: string | null;
  canalSaisie?: CanalSaisie;
  provisoireJusquAu?: string | null;
}

/** Un dossier et tout ce que la direction doit voir avant de décider. */
export interface DossierInscriptionDto {
  id: string;
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  sexe: 'M' | 'F';
  dateNaissance: string;
  naissanceApproximative: boolean;
  photo: boolean;
  classeId: string;
  classe: string;
  effectif: number;
  capacite: number | null;
  annee: string;
  type: TypeInscription;
  origine: OrigineInscription;
  etablissementOrigine: string | null;
  canal: CanalSaisie;
  statut: StatutDossier;
  motif: string | null;
  soumisLe: string | null;
  enRetard: boolean;
  saisiPar: string | null;
  provisoireJusquAu: string | null;
  nombreRelances: number;
  derniereRelanceLe: string | null;
  piecesManquantes: TypePieceJustificative[];
  piecesAControler: number;
  doublons: RessemblanceDto[];
  fraisInscriptionPayes: boolean;
  responsableConnu: boolean;
}

export type EtapeDossier = 'A_VALIDER' | 'SECRETARIAT' | 'PROVISOIRES' | 'REFUSES';

export interface CompteursDossiersDto {
  aValider: number;
  chezLeSecretariat: number;
  provisoires: number;
  provisoiresEchus: number;
  preinscriptions: number;
}

export interface ResultatLotDto {
  valides: number;
  ecartes: { id: string; eleve: string; raison: string }[];
}

export type CasPiece = 'TOUS' | 'NOUVEAUX' | 'TRANSFERES' | 'ENTREE_LYCEE';

export interface ReglageInscriptionDto {
  pieces: { type: TypePieceJustificative; cas: CasPiece }[];
  relancesActives: boolean;
  premiereRelanceJours: number;
  intervalleJours: number;
  relancesMax: number;
  rappelValidationHeures: number;
  dureeProvisoireJours: number;
  preinscriptionOuverte: boolean;
  preinscriptionMessage: string | null;
  /** Fin de l'adresse publique de la préinscription. */
  adresse: string;
}
