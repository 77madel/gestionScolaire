/** Miroir de com.gestionscolaire.model.enums.Cycle (backend). */
export type Cycle = 'FONDAMENTAL_1' | 'FONDAMENTAL_2' | 'SECONDAIRE' | 'UNIVERSITE';

/** Miroir de com.gestionscolaire.model.enums.ProfilEtablissement (backend). */
export type ProfilEtablissement = 'FONDAMENTAL' | 'SECONDAIRE' | 'FONDAMENTAL_SECONDAIRE' | 'UNIVERSITE';

/** Miroir de com.gestionscolaire.model.enums.Module (backend). */
export type Module = 'NOTES_TRIMESTRIELLES' | 'COMPETENCES' | 'EXAMEN_DEF' | 'EXAMEN_BAC' | 'LMD';

/** Clés des libellés qui changent selon le profil (voir Libelles côté backend). */
export type CleLibelle = 'eleve' | 'eleves' | 'classe' | 'classes' | 'carte';

/** Libellés utilisés tant que le profil n'est pas chargé (vocabulaire scolaire actuel). */
export const LIBELLES_PAR_DEFAUT: Record<CleLibelle, string> = {
  eleve: 'élève',
  eleves: 'élèves',
  classe: 'classe',
  classes: 'classes',
  carte: 'carte scolaire',
};

/** Réponse de GET /api/etablissement/profil. */
export interface ProfilEtablissementDto {
  profil: ProfilEtablissement;
  cyclesAutorises: Cycle[];
  modulesActifs: Module[];
  libelles: Partial<Record<CleLibelle, string>>;
  /** Minutes sans activité avant déconnexion automatique (réglage de l'établissement). */
  delaiInactiviteMinutes?: number | null;
  etablissementId?: string;
}

/** Ordre d'affichage des cycles (du plus jeune au plus avancé). */
export const CYCLES: Cycle[] = ['FONDAMENTAL_1', 'FONDAMENTAL_2', 'SECONDAIRE', 'UNIVERSITE'];

export const LIBELLES_CYCLE: Record<Cycle, string> = {
  FONDAMENTAL_1: 'Fondamental, 1er cycle (1re à 6e année)',
  FONDAMENTAL_2: 'Fondamental, 2nd cycle (7e à 9e année)',
  SECONDAIRE: 'Secondaire (10e, 11e, Terminale)',
  UNIVERSITE: 'Université (LMD)',
};

export const PROFILS: ProfilEtablissement[] = ['FONDAMENTAL', 'SECONDAIRE', 'FONDAMENTAL_SECONDAIRE', 'UNIVERSITE'];

export const LIBELLES_PROFIL: Record<ProfilEtablissement, string> = {
  FONDAMENTAL: 'Fondamental (1re à 9e année)',
  SECONDAIRE: 'Secondaire / lycée (10e à Terminale)',
  FONDAMENTAL_SECONDAIRE: 'Groupe scolaire (fondamental + lycée)',
  UNIVERSITE: 'Université (LMD)',
};
