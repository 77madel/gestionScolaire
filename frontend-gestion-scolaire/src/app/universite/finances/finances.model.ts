import type { Situation, StatutInscription } from '../scolarite.model';

/** AVANCE : trop-perçu reporté d'une inscription à l'autre ; ne se choisit pas à la main. */
export type ModeVersement = 'ESPECES' | 'MOBILE_MONEY' | 'VIREMENT' | 'CHEQUE' | 'AVANCE';
export type TypeOperation = 'VERSEMENT' | 'ANNULATION' | 'AVANCE_UTILISEE' | 'AVANCE_RECUE';
export type TypeRemise = 'BOURSE' | 'EXONERATION' | 'REMISE' | 'PRISE_EN_CHARGE';
export type StatutRemise = 'A_VALIDER' | 'VALIDEE' | 'REFUSEE' | 'ANNULEE';
export type EtatRapprochement = 'RAPPROCHE' | 'ECART' | 'A_ATTRIBUER' | 'ECARTE';

export const STATUT_NORMAL = 'Normal';
/** Comme sur le serveur : au-delà, c'est une faute de frappe. */
export const MONTANT_MAX = 1_000_000_000;

/** frais moins remises = du ; du moins verse = reste, ou avance si l'étudiant a trop payé. */
export interface CompteDto {
  frais: number;
  remises: number;
  du: number;
  verse: number;
  reste: number;
  avance: number;
  retard: number;
}

export interface VersementSaisieDto {
  montant: number;
  mode: ModeVersement;
  reference: string | null;
  date: string;
  /** La personne déclare payer plus que ce qui reste dû. */
  avance: boolean;
}

export interface OperationDto {
  id: string;
  numero: string;
  type: TypeOperation;
  montant: number;
  mode: ModeVersement;
  reference: string | null;
  dateOperation: string;
  date: string;
  par: string | null;
  motif: string | null;
  /** Motif, si ce versement a été annulé. */
  annulation: string | null;
  recu: boolean;
}

export interface EcheanceDto {
  date: string;
  montant: number;
  regle: number;
  enRetard: boolean;
}

export interface EcheanceSaisieDto {
  date: string;
  montant: number;
}

export interface RemiseDto {
  id: string;
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  formation: string;
  niveau: number;
  type: TypeRemise;
  pourcentage: number | null;
  montant: number;
  organisme: string | null;
  motif: string;
  nomFichier: string;
  statut: StatutRemise;
  saisieLe: string;
  saisiePar: string | null;
  decideeLe: string | null;
  decideePar: string | null;
  decisionMotif: string | null;
  /** Saisie par la personne connectée, qui ne peut donc pas la valider. */
  mienne: boolean;
}

export interface RemiseSaisie {
  inscription: string;
  type: TypeRemise;
  pourcentage: number | null;
  montant: number | null;
  organisme: string;
  motif: string;
  decision: File;
}

export interface MonCompteDto {
  inscriptionId: string;
  annee: string;
  formation: string;
  niveau: number;
  compte: CompteDto;
  remises: { type: TypeRemise; organisme: string | null; montant: number }[];
  echeances: EcheanceDto[];
  operations: OperationDto[];
}

export interface TotalModeDto {
  mode: ModeVersement;
  nombre: number;
  montant: number;
}

export interface CaisseDto {
  id: string;
  caissier: string | null;
  jour: string;
  fond: number;
  ouverteLe: string;
  fermeeLe: string | null;
  fermeePar: string | null;
  /** Espèces qui doivent se trouver dans la caisse. */
  attendu: number;
  compte: number | null;
  ecart: number | null;
  explication: string | null;
  totaux: TotalModeDto[];
}

export interface LigneCaisseDto {
  numero: string;
  heure: string;
  type: TypeOperation;
  etudiant: string;
  mode: ModeVersement;
  reference: string | null;
  montant: number;
}

export interface CaisseDetailDto {
  caisse: CaisseDto;
  lignes: LigneCaisseDto[];
}

export interface MaCaisseDto {
  exigee: boolean;
  fermeeAujourdhui: boolean;
  ouverte: CaisseDetailDto | null;
}

/** Relevé de l'opérateur mobile, ou de la banque. */
export type CanalReleve = 'MOBILE' | 'BANQUE';

export interface PaiementMobileDto {
  id: string;
  reference: string;
  montant: number;
  jour: string;
  telephone: string | null;
  libelle: string | null;
  matricule: string | null;
  etat: EtatRapprochement;
  etudiant: string | null;
  recu: string | null;
  enregistre: number | null;
  motifEcart: string | null;
}

export interface RapprochementDto {
  lignes: PaiementMobileDto[];
  /** Reçus dont la référence n'est sur aucun relevé couvrant leur date. */
  absents: { recu: string; reference: string; montant: number; jour: string; etudiant: string }[];
}

export interface ImportMobileDto {
  nouvelles: number;
  dejaConnues: number;
  rejets: { ligne: number; motif: string }[];
}

export interface LigneSituationDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  formationId: string;
  formation: string;
  niveau: number;
  statut: StatutInscription;
  situation: Situation;
  compte: CompteDto;
  retardDepuis: string | null;
  derniereRelance: string | null;
  relances: number;
}

export interface SituationFinanciereDto {
  total: CompteDto;
  /** Intitulé des formations de l'année, par identifiant. */
  formations: Record<string, string>;
  /** Lignes qui répondent aux filtres ; `lignes` n'en donne qu'une page. */
  nombre: number;
  lignes: LigneSituationDto[];
}

export interface RelanceResultatDto {
  envoyees: number;
  sansContact: number;
  ignores: number;
}

export interface ReglageFinanceDto {
  statuts: string[];
  caisseExigee: boolean;
  relanceAuto: boolean;
  relanceDelai: number;
  relanceFrequence: number;
  journal: string;
  compteEtudiants: string;
  compteEspeces: string;
  compteMobileMoney: string;
  compteVirement: string;
  compteCheque: string;
}

export interface TrancheDto {
  echeance: string;
  /** Pourcentage du montant dû. */
  part: number;
}

export interface EncaissementsDto {
  operations: number;
  encaisse: number;
  totaux: TotalModeDto[];
}

export const LIBELLES_MODE: Record<ModeVersement, string> = {
  ESPECES: 'Espèces',
  MOBILE_MONEY: 'Mobile money',
  VIREMENT: 'Virement',
  CHEQUE: 'Chèque',
  AVANCE: 'Avance reportée',
};

export const MODES_SAISIE: ModeVersement[] = ['ESPECES', 'MOBILE_MONEY', 'VIREMENT', 'CHEQUE'];

export const LIBELLES_REMISE: Record<TypeRemise, string> = {
  BOURSE: 'Bourse',
  EXONERATION: 'Exonération',
  REMISE: 'Remise',
  PRISE_EN_CHARGE: 'Prise en charge',
};

type Etiquette = { libelle: string; badge: string };
const badge = (couleur: string): string => `badge-statut badge-statut--${couleur}`;

export const STATUTS_REMISE: Record<StatutRemise, Etiquette> = {
  A_VALIDER: { libelle: 'À valider', badge: badge('orange') },
  VALIDEE: { libelle: 'Validée', badge: badge('vert') },
  REFUSEE: { libelle: 'Refusée', badge: badge('rouge') },
  ANNULEE: { libelle: 'Annulée', badge: badge('gris') },
};

export const ETATS_RAPPROCHEMENT: Record<EtatRapprochement, Etiquette> = {
  A_ATTRIBUER: { libelle: 'À attribuer', badge: badge('orange') },
  ECART: { libelle: 'Montant différent', badge: badge('rouge') },
  RAPPROCHE: { libelle: 'Rapproché', badge: badge('vert') },
  ECARTE: { libelle: 'Écarté', badge: badge('gris') },
};

/** Une annulation et une avance reportée ailleurs sortent du compte. */
export function sortie(type: TypeOperation): boolean {
  return type === 'ANNULATION' || type === 'AVANCE_UTILISEE';
}

export function etatEcheance(e: EcheanceDto): Etiquette {
  if (e.regle >= e.montant) return { libelle: 'Réglée', badge: badge('vert') };
  return e.enRetard ? { libelle: 'En retard', badge: badge('rouge') } : { libelle: 'À venir', badge: badge('gris') };
}
