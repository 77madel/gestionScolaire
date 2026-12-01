import { Role } from './enums';

export interface UtilisateurDto {
  id: string;
  nom: string;
  prenom: string;
  login: string;
  email: string | null;
  telephone: string | null;
  role: Role;
  statutActif: boolean;
  dateCreation: string;
  derniereConnexion: string | null;
}

export interface UtilisateurCreateDto {
  nom: string;
  prenom: string;
  login: string;
  motDePasse: string;
  email: string | null;
  telephone: string | null;
  role: Role;
}
