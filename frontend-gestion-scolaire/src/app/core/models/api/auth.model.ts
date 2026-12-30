import { Role } from './enums';

export interface LoginRequest {
  login: string;
  motDePasse: string;
  /** Second facteur, seulement quand le serveur le demande. */
  code?: string;
}

/** Réponse 428 : le mot de passe est bon, il manque le code. qr, cle et codesSecours : pour relier le téléphone la première fois. */
export interface EtapeConnexion {
  etape: 'CODE' | 'ENROLEMENT';
  message: string;
  qr: string | null;
  cle: string | null;
  codesSecours: string[] | null;
}

export interface LoginResponse {
  token: string;
  refreshToken: string;
  type: string;
  userId: string;
  login: string;
  role: Role;
  /** Nom du rôle créé par la direction ; null ou absent quand le compte a un rôle connu de l'application. */
  nomRole?: string | null;
}

export interface RefreshRequest {
  refreshToken: string;
}

export interface DemandeReinitialisationRequest {
  identifiant: string;
}

export interface ReinitialisationMotDePasseRequest {
  token: string;
  nouveauMotDePasse: string;
}

/** Ce qui est réellement conservé côté client (localStorage) après connexion. */
export interface SessionUtilisateur {
  token: string;
  refreshToken: string;
  userId: string;
  login: string;
  role: Role;
  /** Nom du rôle créé par la direction ; null ou absent quand le compte a un rôle connu de l'application. */
  nomRole?: string | null;
}

/** Réponse à un code reçu par SMS : une session, ou les comptes parmi lesquels choisir. */
export interface ReponseCodeSms {
  session: LoginResponse | null;
  choix: { compte: string; nom: string; ecole: string }[];
}
