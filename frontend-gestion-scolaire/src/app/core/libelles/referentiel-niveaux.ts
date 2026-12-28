import { Cycle } from '../models/api/profil.model';

export interface NiveauReferentiel {
  libelle: string;
  ordre: number;
}

/**
 * Niveaux proposés à la création selon le cycle (système éducatif malien). Les séries du lycée
 * (sciences exactes, lettres...) ne sont pas codées ici : elles se paramètrent comme filières.
 */
export const REFERENTIEL_NIVEAUX: Record<Cycle, NiveauReferentiel[]> = {
  FONDAMENTAL_1: [
    { libelle: '1re année', ordre: 1 },
    { libelle: '2e année', ordre: 2 },
    { libelle: '3e année', ordre: 3 },
    { libelle: '4e année', ordre: 4 },
    { libelle: '5e année', ordre: 5 },
    { libelle: '6e année', ordre: 6 },
  ],
  FONDAMENTAL_2: [
    { libelle: '7e année', ordre: 7 },
    { libelle: '8e année', ordre: 8 },
    { libelle: '9e année', ordre: 9 },
  ],
  SECONDAIRE: [
    { libelle: '10e année', ordre: 10 },
    { libelle: '11e année', ordre: 11 },
    { libelle: 'Terminale', ordre: 12 },
  ],
  UNIVERSITE: [
    { libelle: 'Licence 1', ordre: 13 },
    { libelle: 'Licence 2', ordre: 14 },
    { libelle: 'Licence 3', ordre: 15 },
    { libelle: 'Master 1', ordre: 16 },
    { libelle: 'Master 2', ordre: 17 },
  ],
};
