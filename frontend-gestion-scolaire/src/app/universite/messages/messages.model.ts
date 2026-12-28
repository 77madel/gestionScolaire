/** Miroirs de com.gestionscolaire.universite.web.MessageDtos (backend). */

export type TypeMessage =
  | 'CANDIDATURE'
  | 'REINSCRIPTION'
  | 'RELANCE'
  | 'EMPLOI_DU_TEMPS'
  | 'ABSENCE'
  | 'COURS'
  | 'EXAMEN'
  | 'RESULTATS'
  | 'DEMANDE'
  | 'STAGE'
  | 'BIBLIOTHEQUE'
  | 'GARANT'
  | 'DOSSIER'
  | 'ANNONCE';

export const TYPES_MESSAGE: Record<TypeMessage, string> = {
  CANDIDATURE: 'Candidature',
  REINSCRIPTION: 'Réinscription',
  RELANCE: 'Relance de paiement',
  EMPLOI_DU_TEMPS: 'Emploi du temps',
  ABSENCE: 'Absences',
  COURS: 'Cours et devoirs',
  EXAMEN: 'Examen',
  RESULTATS: 'Résultats',
  DEMANDE: 'Demande',
  STAGE: 'Stage ou mémoire',
  BIBLIOTHEQUE: 'Bibliothèque',
  GARANT: 'Avis au garant',
  DOSSIER: "Dossier de l'étudiant",
  ANNONCE: 'Annonce',
};

export type CanalMessage = 'EMAIL' | 'SMS';

export const CANAUX: Record<CanalMessage, string> = { EMAIL: 'Courriel', SMS: 'SMS' };

export type StatutMessage = 'EN_ATTENTE' | 'ENVOYE' | 'ECHEC' | 'PLAFOND' | 'SANS_ADRESSE' | 'ANNULE';

export const STATUTS_MESSAGE: Record<StatutMessage, { libelle: string; badge: string }> = {
  EN_ATTENTE: { libelle: 'En attente', badge: 'badge-statut badge-statut--bleu' },
  ENVOYE: { libelle: 'Envoyé', badge: 'badge-statut badge-statut--vert' },
  ECHEC: { libelle: 'Échec', badge: 'badge-statut badge-statut--rouge' },
  PLAFOND: { libelle: 'Limite de SMS atteinte', badge: 'badge-statut badge-statut--orange' },
  SANS_ADRESSE: { libelle: 'Sans adresse', badge: 'badge-statut badge-statut--orange' },
  ANNULE: { libelle: 'Annulé', badge: 'badge-statut badge-statut--gris' },
};

export interface MessageDto {
  id: string;
  type: TypeMessage;
  canal: CanalMessage;
  destinataire: string;
  adresse: string | null;
  objet: string | null;
  contenu: string;
  segments: number;
  statut: StatutMessage;
  erreur: string | null;
  tentatives: number;
  creeLe: string;
  envoyeLe: string | null;
}

/** Seul un message non remis repart. */
export function renvoyable(m: MessageDto): boolean {
  return m.statut === 'ECHEC' || m.statut === 'PLAFOND' || m.statut === 'SANS_ADRESSE';
}

export interface MessagesDto {
  lignes: MessageDto[];
  total: number;
  pages: number;
}

export interface FiltreMessages {
  statut: StatutMessage | '';
  canal: CanalMessage | '';
  type: TypeMessage | '';
  annonce: string;
  recherche: string;
}

export interface ResumeMessagesDto {
  smsEnvoyes: number;
  smsEnAttente: number;
  /** Null : sans limite. */
  smsPlafond: number | null;
  emailConfigure: boolean;
  smsConfigure: boolean;
}

export interface RenvoiResultatDto {
  renvoyes: number;
  impossibles: number;
}

export interface ModeleSaisieDto {
  parEmail: boolean;
  parSms: boolean;
  objet: string;
  texte: string;
  texteSms: string;
}

export interface ModeleDto extends ModeleSaisieDto {
  type: TypeMessage;
  libelle: string;
  mots: string[];
  /** Diffère du texte de départ. */
  modifie: boolean;
}

export interface ApercuDto {
  objet: string;
  texte: string;
  texteSms: string;
  segments: number;
}

export interface ReglageMessageDto {
  smsPlafond: number | null;
  smsAlerte: number;
}

export type CibleAnnonce = 'UNIVERSITE' | 'UNITE' | 'FORMATION' | 'GROUPE';

export interface AnnonceSaisieDto {
  anneeId: string;
  titre: string;
  texte: string;
  cible: CibleAnnonce;
  uniteId: string | null;
  formationId: string | null;
  niveau: number | null;
  groupeId: string | null;
  etudiants: boolean;
  enseignants: boolean;
  parEmail: boolean;
  parSms: boolean;
}

export interface ApercuAnnonceDto {
  cible: string;
  etudiants: number;
  enseignants: number;
  emails: number;
  sms: number;
  /** Ni compte, ni adresse dans les canaux choisis. */
  nonJoints: number;
  smsRestants: number | null;
  message: ApercuDto | null;
}

export interface AnnonceUniversiteDto {
  id: string;
  titre: string;
  texte: string;
  cible: string;
  etudiants: boolean;
  enseignants: boolean;
  parEmail: boolean;
  parSms: boolean;
  destinataires: number;
  envoyes: number;
  enAttente: number;
  nonRemis: number;
  auteur: string | null;
  publieeLe: string;
  retireeLe: string | null;
  modifiable: boolean;
}
