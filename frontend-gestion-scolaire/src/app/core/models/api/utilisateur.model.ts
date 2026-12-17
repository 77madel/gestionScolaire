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
}

export interface UtilisateurCreateDto {
  nom: string;
  prenom: string;
  login: string;
  email: string;
  telephone: string | null;
  role: Role;
}
