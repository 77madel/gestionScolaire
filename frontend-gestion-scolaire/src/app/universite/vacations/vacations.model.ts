import { aujourdHui } from '../bornes-dates';
import { TypeGroupe } from '../scolarite.model';
import { ModeVersement } from '../finances/finances.model';
import { SeanceDto } from '../planning/planning.model';

export type StatutEnseignant = 'PERMANENT' | 'VACATAIRE' | 'MISSIONNAIRE';
export type TypePiece = 'IDENTITE' | 'DIPLOME' | 'CV' | 'AUTORISATION' | 'BANQUE' | 'AUTRE';
export type EtapeHeure = 'NON_DECLAREE' | 'A_VALIDER' | 'A_APPROUVER' | 'APPROUVEE' | 'EN_PAIEMENT' | 'PAYEE';
export type StatutEtat = 'A_PAYER' | 'PAYE' | 'ANNULE';

export interface RegleServiceDto {
  statut: StatutEnseignant;
  heuresDues: number | null;
  heuresMax: number | null;
  contratExige: boolean;
  /** En % du montant brut. */
  retenue: number;
  pieces: TypePiece[];
}

export interface ReglageVacationDto {
  poidsCm: number;
  poidsTd: number;
  poidsTp: number;
  alerteJours: number;
  statuts: RegleServiceDto[];
}

export interface TauxDto {
  id: string | null;
  grade: string | null;
  type: TypeGroupe | null;
  montant: number;
  depuis: string;
}

/** En heures. validees comprend les heures déjà approuvées. */
export interface VolumesDto {
  prevues: number;
  faites: number;
  validees: number;
  approuvees: number;
}

export interface EnseignantServiceDto {
  id: string;
  nom: string;
  matricule: string;
  specialite: string | null;
  telephone: string | null;
  email: string | null;
  actif: boolean;
  statut: StatutEnseignant | null;
  grade: string | null;
  volumes: VolumesDto;
  /** Heures prévues, comptées avec le poids de chaque type. */
  service: number;
  serviceApprouve: number;
  heuresDues: number | null;
  heuresMax: number | null;
  /** Absentes pour qui ne gère pas les dossiers, comme alerteContrat. */
  manquantes: TypePiece[] | null;
  alerteContrat: string | null;
}

export interface LigneServiceDto {
  ecCode: string;
  ecIntitule: string;
  type: TypeGroupe;
  groupes: string[];
  derogation: string | null;
  volumes: VolumesDto;
}

export interface DossierDto {
  statut: StatutEnseignant;
  grade: string | null;
  diplome: string | null;
  organisme: string | null;
  adresse: string | null;
  paiement: string | null;
  heuresDues: number | null;
  heuresMax: number | null;
}

export interface PieceEnseignantDto {
  id: string;
  type: TypePiece;
  nom: string;
  deposeeLe: string;
}

export interface ContratDto {
  id: string;
  numero: string;
  objet: string;
  debut: string;
  fin: string | null;
  heures: number | null;
  heuresPayees: number;
  taux: number | null;
  fichier: string | null;
  arreteLe: string | null;
  motif: string | null;
  enCours: boolean;
  finProche: boolean;
  supprimable: boolean;
}

export interface ContratSaisieDto {
  objet: string;
  debut: string;
  fin: string | null;
  heures: number | null;
  taux: number | null;
}

export interface FicheEnseignantDto {
  enseignant: EnseignantServiceDto;
  lignes: LigneServiceDto[];
  dossier: DossierDto | null;
  pieces: PieceEnseignantDto[] | null;
  contrats: ContratDto[] | null;
  etats: EtatVacationDto[] | null;
}

export interface HeureDto {
  seance: SeanceDto;
  etape: EtapeHeure;
  appel: boolean;
  cahier: boolean;
  valideeLe: string | null;
  valideePar: string | null;
  approuveeLe: string | null;
  approuveePar: string | null;
  etat: string | null;
}

export interface HeuresDto {
  nombres: Partial<Record<EtapeHeure, number>>;
  heures: HeureDto[];
}

/** service et payees sont en minutes. */
export interface LigneEtatDto {
  debut: string;
  fin: string;
  ecCode: string;
  ecIntitule: string;
  type: TypeGroupe;
  groupes: string[];
  contrat: string | null;
  service: number;
  payees: number;
  taux: number;
  montant: number;
}

export interface ApercuEtatDto {
  enseignantId: string;
  enseignant: string;
  statut: StatutEnseignant | null;
  probleme: string | null;
  lignes: LigneEtatDto[];
  blocages: { debut: string; ecIntitule: string; type: TypeGroupe; motif: string }[];
  brut: number;
  tauxRetenue: number;
  retenue: number;
  net: number;
}

export interface EtatVacationDto {
  id: string;
  numero: string;
  enseignantId: string;
  enseignant: string;
  jusquAu: string;
  statut: StatutEtat;
  brut: number;
  tauxRetenue: number;
  retenue: number;
  net: number;
  creeLe: string;
  creePar: string | null;
  payeLe: string | null;
  payePar: string | null;
  mode: ModeVersement | null;
  reference: string | null;
  motif: string | null;
}

export interface EtatDetailDto {
  etat: EtatVacationDto;
  lignes: LigneEtatDto[];
}

export interface PaiementEtatDto {
  payeLe: string;
  mode: ModeVersement;
  reference: string | null;
}

export const STATUTS_ENSEIGNANT: Record<StatutEnseignant, string> = { PERMANENT: 'Permanent', VACATAIRE: 'Vacataire', MISSIONNAIRE: 'Missionnaire' };

export const PIECES: Record<TypePiece, string> = {
  IDENTITE: "Pièce d'identité",
  DIPLOME: 'Diplôme',
  CV: 'CV',
  AUTORISATION: "Autorisation de l'employeur",
  BANQUE: 'Coordonnées bancaires',
  AUTRE: 'Autre document',
};

export const ETAPES: Record<EtapeHeure, { libelle: string; badge: string }> = {
  NON_DECLAREE: { libelle: 'Non déclarée', badge: 'badge-statut badge-statut--rouge' },
  A_VALIDER: { libelle: 'À valider', badge: 'badge-statut badge-statut--orange' },
  A_APPROUVER: { libelle: 'À approuver', badge: 'badge-statut badge-statut--orange' },
  APPROUVEE: { libelle: 'Approuvée', badge: 'badge-statut badge-statut--bleu' },
  EN_PAIEMENT: { libelle: 'En paiement', badge: 'badge-statut badge-statut--bleu' },
  PAYEE: { libelle: 'Payée', badge: 'badge-statut badge-statut--vert' },
};
export const CODES_ETAPE = Object.keys(ETAPES) as EtapeHeure[];

export const STATUTS_ETAT: Record<StatutEtat, { libelle: string; badge: string }> = {
  A_PAYER: { libelle: 'À payer', badge: 'badge-statut badge-statut--orange' },
  PAYE: { libelle: 'Payé', badge: 'badge-statut badge-statut--vert' },
  ANNULE: { libelle: 'Annulé', badge: 'badge-statut badge-statut--gris' },
};

export function dureeSeance(seance: { debut: string; fin: string }): number {
  return (new Date(seance.fin).getTime() - new Date(seance.debut).getTime()) / 3_600_000;
}

export function manque(pieces: TypePiece[]): string {
  return pieces.map((p) => (p === 'CV' ? 'CV' : PIECES[p].toLowerCase())).join(', ');
}

export function etatContrat(c: ContratDto): { libelle: string; badge: string } {
  if (c.enCours) return c.finProche ? { libelle: 'Finit bientôt', badge: 'badge-statut badge-statut--orange' } : { libelle: 'En cours', badge: 'badge-statut badge-statut--vert' };
  if (c.arreteLe) return { libelle: 'Arrêté', badge: 'badge-statut badge-statut--rouge' };
  return c.debut > aujourdHui() ? { libelle: 'À venir', badge: 'badge-statut badge-statut--bleu' } : { libelle: 'Terminé', badge: 'badge-statut badge-statut--gris' };
}
