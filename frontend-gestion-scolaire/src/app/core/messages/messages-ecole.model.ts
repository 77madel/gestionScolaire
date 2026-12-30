import { Cycle } from '../models/api/profil.model';

export type TypeMessageFamille = 'ABSENCE' | 'RETARD' | 'BULLETIN' | 'BULLETIN_RETENU' | 'ECHEANCE' | 'PAIEMENT' | 'PIECES' | 'CONVOCATION' | 'RENDEZ_VOUS' | 'REUNION' | 'REINSCRIPTION' | 'ANNONCE' | 'ACCORD' | 'REPONSE' | 'CODE';
export type CanalMessageFamille = 'APPLICATION' | 'WHATSAPP' | 'SMS' | 'EMAIL';
export type StatutMessageFamille = 'EN_ATTENTE' | 'ENVOYE' | 'DELIVRE' | 'LU' | 'ECHEC' | 'PLAFOND' | 'ESSAI';
export type PorteeAnnonce = 'ETABLISSEMENT' | 'CYCLE' | 'NIVEAU' | 'CLASSE' | 'PERSONNEL';
export type TypeRendezVous = 'RENDEZ_VOUS' | 'CONVOCATION' | 'REUNION';
export type StatutRendezVous = 'PROPOSE' | 'CONFIRME' | 'REPORTE' | 'HONORE' | 'ABSENT' | 'ANNULE';

export const TYPES_MESSAGE: Record<TypeMessageFamille, string> = {
  ABSENCE: 'Absence', RETARD: 'Retard', BULLETIN: 'Bulletin', BULLETIN_RETENU: 'Bulletin retenu', ECHEANCE: "Rappel d'échéance", PAIEMENT: 'Paiement reçu', PIECES: 'Pièces à fournir', CONVOCATION: 'Convocation', RENDEZ_VOUS: 'Rendez-vous',
  REUNION: 'Réunion de parents', REINSCRIPTION: 'Réinscription', ANNONCE: 'Annonce', ACCORD: 'Accord pour WhatsApp', REPONSE: 'Réponse automatique', CODE: 'Code pour ouvrir un bulletin',
};
export const CANAUX_MESSAGE: Record<CanalMessageFamille, string> = { APPLICATION: 'Application', WHATSAPP: 'WhatsApp', SMS: 'SMS', EMAIL: 'E-mail' };
export const STATUTS_MESSAGE: Record<StatutMessageFamille, { libelle: string; couleur: string }> = {
  EN_ATTENTE: { libelle: 'En attente', couleur: 'orange' }, ENVOYE: { libelle: 'Envoyé', couleur: 'bleu' }, DELIVRE: { libelle: 'Reçu', couleur: 'vert' }, LU: { libelle: 'Lu', couleur: 'vert' },
  ECHEC: { libelle: 'Échec', couleur: 'rouge' }, PLAFOND: { libelle: 'Budget atteint', couleur: 'rouge' }, ESSAI: { libelle: 'Essai, non envoyé', couleur: 'gris' },
};
export const TYPES_RENDEZ_VOUS: Record<TypeRendezVous, string> = { RENDEZ_VOUS: 'Rendez-vous', CONVOCATION: 'Convocation', REUNION: 'Réunion de parents' };
export const STATUTS_RENDEZ_VOUS: Record<StatutRendezVous, { libelle: string; couleur: string }> = {
  PROPOSE: { libelle: 'Sans réponse', couleur: 'orange' }, CONFIRME: { libelle: 'Confirmé', couleur: 'vert' }, REPORTE: { libelle: 'À reporter', couleur: 'orange' }, HONORE: { libelle: 'Venu', couleur: 'vert' },
  ABSENT: { libelle: 'Pas venu', couleur: 'rouge' }, ANNULE: { libelle: 'Annulé', couleur: 'gris' },
};

export interface MessageFamilleDto {
  id: string;
  creeLe: string;
  type: TypeMessageFamille;
  objet: string;
  destinataire: string;
  eleve: string | null;
  canal: CanalMessageFamille;
  adresse: string | null;
  contenu: string;
  statut: StatutMessageFamille;
  envoyeLe: string | null;
  delivreLe: string | null;
  erreur: string | null;
  cout: number;
  /** Envoyé à la place d'un autre qui n'est pas passé. */
  remplace: boolean;
}

export interface MessageRecuDto { id: string; le: string; type: TypeMessageFamille; objet: string; contenu: string; eleve: string | null; vocal: boolean }

export interface MesMessagesDto {
  messages: MessageRecuDto[];
  suite: boolean;
  langue: string;
  vocaux: TypeMessageFamille[];
  whatsappPropose: boolean;
  whatsappAccord: boolean;
  numeroWhatsapp: string | null;
}

export interface ReglageMessagesDto {
  essai: boolean;
  whatsappNumeroId: string | null;
  smsSecoursMinutes: number;
  coutWhatsapp: number;
  coutSms: number;
  plafond: number | null;
  alertePct: number;
}

export interface EtatMessagesDto {
  reglage: ReglageMessagesDto;
  serveurWhatsapp: boolean;
  serveurSms: boolean;
  serveurEmail: boolean;
  depense: number;
  accords: number;
  accordsAttendus: number;
  arrets: number;
  sansReponse: number;
}

export interface ModeleMessageDto {
  type: TypeMessageFamille;
  libelle: string;
  modifiable: boolean;
  texte: string;
  propose: string;
  variables: string[];
  whatsappNom: string | null;
  texteMeta: string;
  exemple: string;
  sms: number;
  vocaux: string[];
}

export interface NumeroAVerifierDto { tuteurId: string; nom: string; telephone: string; motif: string; depuis: string; enfants: { id: string; nom: string }[] }

export interface AnnonceSaisieDto { portee: PorteeAnnonce; cibleId: string | null; cycle: Cycle | null; titre: string; message: string; confirme: boolean }

export interface EstimationMessagesDto {
  destinataires: number;
  dansApplication: number;
  canaux: Partial<Record<CanalMessageFamille, number>>;
  sansMoyen: number;
  cout: number;
  resteBudget: number | null;
  aConfirmer: boolean;
}

export interface AnnonceEcoleDto {
  id: string;
  le: string;
  titre: string | null;
  message: string;
  portee: PorteeAnnonce;
  cible: string | null;
  expediteur: string | null;
  destinataires: number;
  cout: number | null;
  suivi: Partial<Record<StatutMessageFamille, number>>;
}

export interface RendezVousSaisiDto { eleveId: string | null; classeId: string | null; type: TypeRendezVous; dateHeure: string; objet: string; confirme: boolean }

export interface RendezVousDto {
  id: string;
  eleveId: string;
  eleve: string;
  parent: string;
  telephone: string;
  type: TypeRendezVous;
  dateHeure: string;
  objet: string;
  demandeParParent: boolean;
  statut: StatutRendezVous;
  reponse: string | null;
  reponduLe: string | null;
}
