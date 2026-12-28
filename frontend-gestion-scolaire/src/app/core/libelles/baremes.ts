import { Cycle } from '../models/api/profil.model';

/**
 * Note maximale d'une évaluation selon le cycle (miroir de ReglesCycle.bareme().noteMax() côté
 * backend, qui refuse de toute façon un barème plus élevé). Les moyennes du 1er cycle du
 * fondamental sont exprimées sur 10, celles des autres cycles sur 20.
 */
export const BAREME_MAX_PAR_CYCLE: Record<Cycle, number> = {
  FONDAMENTAL_1: 10,
  FONDAMENTAL_2: 20,
  SECONDAIRE: 20,
  UNIVERSITE: 20,
};

/** Barème par défaut quand le cycle de la classe n'est pas connu (calcul historique). */
export const BAREME_MAX_PAR_DEFAUT = 20;
