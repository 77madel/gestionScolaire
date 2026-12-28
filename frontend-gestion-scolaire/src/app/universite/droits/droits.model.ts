import { Role } from '../../core/models/api/enums';

/** Miroir de com.gestionscolaire.universite.model.Droit (backend). */
export type Droit =
  | 'STRUCTURE_GERER'
  | 'ANNEES_OUVRIR'
  | 'ANNEES_GERER'
  | 'GROUPES_GERER'
  | 'MAQUETTES_VALIDER'
  | 'MAQUETTES_GERER'
  | 'INSCRIPTIONS_VOIR'
  | 'CARTES_VOIR'
  | 'DEPARTS_VOIR'
  | 'INSCRIPTIONS_DEROGER'
  | 'ADMISSIONS_VOIR'
  | 'ADMISSIONS_DECIDER'
  | 'INSCRIPTIONS_ADMIS'
  | 'ADMISSIONS_GERER'
  | 'PAIEMENTS_ANNULER'
  | 'MOBILES_RAPPROCHER'
  | 'FINANCES_VOIR'
  | 'PAIEMENTS_ENCAISSER'
  | 'AIDES_VALIDER'
  | 'FRAIS_GERER'
  | 'DEPENSES_GERER'
  | 'INSCRIPTIONS_GERER'
  | 'CARTES_GERER'
  | 'GARANTS_GERER'
  | 'DEPARTS_DECIDER'
  | 'DEPARTS_GERER'
  | 'ETUDIANTS_MODIFIER'
  | 'SANCTIONS_GERER'
  | 'DOUBLONS_SIGNALER'
  | 'DOUBLONS_DECIDER'
  | 'DOSSIERS_ARCHIVER'
  | 'DEMANDES_TRAITER'
  | 'STAGES_VOIR'
  | 'STAGES_GERER'
  | 'MEMOIRES_VOIR'
  | 'MEMOIRES_DECIDER'
  | 'SOUTENANCES_PLANIFIER'
  | 'BIBLIOTHEQUE_GERER'
  | 'ENSEIGNANTS_GERER'
  | 'VACATIONS_VOIR'
  | 'HEURES_VALIDER'
  | 'HEURES_APPROUVER'
  | 'CONTRATS_GERER'
  | 'ETATS_ANNULER'
  | 'ETATS_PAYER'
  | 'ENQUETES_GERER'
  | 'SALLES_GERER'
  | 'AFFECTATIONS_GERER'
  | 'PLANNING_GERER'
  | 'FERIES_GERER'
  | 'COURS_VOIR'
  | 'PRESENCES_VOIR'
  | 'APPELS_CORRIGER'
  | 'JUSTIFICATIFS_DECIDER'
  | 'EXAMENS_GERER'
  | 'NOTES_VERROUILLER'
  | 'NOTES_VOIR'
  | 'NOTES_SAISIR'
  | 'JURYS_ROUVRIR'
  | 'JURYS_VOIR'
  | 'JURYS_CONSTITUER'
  | 'DIPLOMES_VOIR'
  | 'DIPLOMES_ANNULER'
  | 'DIPLOMES_EDITER'
  | 'SEMESTRES_RECONNAITRE'
  | 'ANNONCES_PUBLIER'
  | 'MESSAGES_VOIR'
  | 'STATISTIQUES_VOIR'
  | 'ETATS_TUTELLE_GERER'
  | 'JOURNAL_VOIR'
  | 'VITRINE_GERER';

export interface DroitDto {
  code: Droit;
  libelle: string;
  /** Droits donnés en même temps, sans lesquels celui-ci ne sert à rien. */
  suppose: Droit[];
  /** Sans effet pour un compte limité à une partie de l'université. */
  toutUniversite: boolean;
}

export interface ModuleDroitsDto {
  nom: string;
  droits: DroitDto[];
}

export interface RoleDto {
  /** Null pour un rôle de base qui a encore les droits par défaut. */
  id: string | null;
  base: Role;
  /** Null pour un rôle de base. */
  nom: string | null;
  droits: Droit[];
  comptes: number;
}

export type RoleSaisieDto = Omit<RoleDto, 'comptes'>;

export interface CompteDroitsDto {
  id: string;
  nom: string;
  login: string;
  base: Role;
  roleId: string | null;
  /** Unités et formations auxquelles le compte est limité ; vides quand il voit toute l'université. */
  unites: string[];
  formations: string[];
}

export type PerimetreDto = Pick<CompteDroitsDto, 'unites' | 'formations'>;

export interface DroitTemporaireDto {
  id: string;
  utilisateurId: string;
  nom: string;
  droit: string;
  jusquAu: string;
  motif: string;
  enCours: boolean;
}

export interface DroitTemporaireSaisieDto {
  utilisateurId: string;
  droit: Droit | '';
  jusquAu: string;
  motif: string;
}

export interface DroitsDto {
  modules: ModuleDroitsDto[];
  roles: RoleDto[];
  comptes: CompteDroitsDto[];
  temporaires: DroitTemporaireDto[];
}

/** Coche ou décoche un droit, avec ceux qu'il suppose ou ceux qui le supposent. */
export function basculer(choix: ReadonlySet<Droit>, droit: DroitDto, tous: DroitDto[]): Set<Droit> {
  const suite = new Set(choix);
  if (suite.delete(droit.code)) {
    tous.filter((d) => d.suppose.includes(droit.code)).forEach((d) => suite.delete(d.code));
  } else {
    [droit.code, ...droit.suppose].forEach((d) => suite.add(d));
  }
  return suite;
}
