import { Cycle } from './profil.model';

export interface NiveauDto {
  id: string;
  libelle: string;
  ordre: number;
  cycle: Cycle;
}
