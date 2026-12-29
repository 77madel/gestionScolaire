import { Cycle } from './profil.model';

export interface NiveauDto {
  id: string;
  libelle: string;
  ordre: number;
  cycle: Cycle;
  /** Notes sur 10 ou sur 20 ; vide : comme les autres niveaux du cycle. */
  bareme?: number | null;
}
