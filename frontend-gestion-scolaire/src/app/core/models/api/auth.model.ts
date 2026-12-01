import { Role } from './enums';

export interface LoginRequest {
  login: string;
  motDePasse: string;
}

export interface LoginResponse {
  token: string;
  refreshToken: string;
  type: string;
  userId: string;
  login: string;
  role: Role;
}

export interface RefreshRequest {
  refreshToken: string;
}

/** Ce qui est réellement conservé côté client (localStorage) après connexion. */
export interface SessionUtilisateur {
  token: string;
  refreshToken: string;
  userId: string;
  login: string;
  role: Role;
}
