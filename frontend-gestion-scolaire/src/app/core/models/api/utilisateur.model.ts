import { Role } from './enums';

export interface UtilisateurDto {
  id: string;
  nom: string;
  prenom: string;
  login: string;
  email: string | null;
  telephone: string | null;
  /** Chemin relatif de la photo de profil - null si aucune n'a été envoyée. */
  photo: string | null;
  role: Role;
  statutActif: boolean;
  dateCreation: string;
  derniereConnexion: string | null;
  motDePasseAChanger: boolean;
  /** Dernier jour d'accès d'un remplaçant ou d'un contractuel ; null : sans fin. */
  finAcces: string | null;
  /** Fin de validité du code provisoire envoyé par SMS ; null s'il n'y en a pas. */
  codeProvisoireExpireLe: string | null;
  /** Rôle créé par la direction, à la place des droits de `role` ; null sinon. */
  roleCreeId: string | null;
  nomRole: string | null;
}

/** Rôle créé par la direction. base : type de compte de ceux qui l'ont. */
export interface RoleCree {
  id: string;
  nom: string;
  base: Role;
}

export interface UtilisateurCreateDto {
  nom: string;
  prenom: string;
  login: string;
  /** Facultatif dans une école quand le téléphone est donné. */
  email: string | null;
  telephone: string | null;
  role: Role;
  finAcces: string | null;
  roleCreeId: string | null;
}
