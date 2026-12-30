import { Role } from '../models/api/enums';

/** Droits d'une école, tels que le serveur les nomme (DroitEcole). */
export type DroitEcole =
  | 'ELEVES_LISTE' | 'ELEVES_DOSSIER' | 'INSCRIRE' | 'ELEVES_SUPPRIMER' | 'ELEVES_EXPORTER' | 'SORTIES_GERER'
  | 'DOCUMENTS_DELIVRER' | 'CARTES_VOIR' | 'CARTES_GERER'
  | 'PAIEMENTS_ENCAISSER' | 'PAIEMENTS_ENSEMBLE' | 'TARIFS_GERER' | 'CAISSES_CONTROLER' | 'DEPENSES'
  | 'ABSENCES_VOIR' | 'ABSENCES_GERER' | 'DISCIPLINE_VOIR' | 'DISCIPLINE_GERER' | 'BILLETS' | 'MANUELS'
  | 'CLASSES_GERER' | 'CLASSES_REPARTIR' | 'EDT_VOIR' | 'EDT_GERER' | 'PERIODES_GERER'
  | 'ENSEIGNANTS_VOIR' | 'ENSEIGNANTS_GERER' | 'ENSEIGNANTS_ABSENCES' | 'HEURES_VOIR' | 'HEURES_GERER'
  | 'NOTES_VOIR' | 'NOTES_GERER' | 'COURS_VOIR' | 'CAHIER' | 'EXAMENS' | 'PASSAGE' | 'ANCIENS'
  | 'STATISTIQUES' | 'ANNONCES' | 'VITRINE';

/** DIRECTION : ce qui ne s'ouvre à personne d'autre que l'administrateur. */
export type Exigence = DroitEcole | 'DIRECTION';

export interface DroitEcoleDto {
  code: DroitEcole;
  libelle: string;
  /** Droits sans lesquels celui-ci ne sert à rien. */
  suppose: DroitEcole[];
}

/** id et nom null : rôle de base ; sinon rôle créé par la direction à partir de `role`. */
export interface RoleDroitsDto {
  id: string | null;
  nom: string | null;
  role: Role;
  droits: DroitEcole[];
  modifie: boolean;
  personnes: number;
}

export interface DroitPersonneDto {
  droit: DroitEcole;
  libelle: string;
  ouvert: boolean;
  jusquAu: string | null;
  motif: string;
  par: string;
  enCours: boolean;
}

export interface PersonneDroitsDto {
  id: string;
  nom: string;
  login: string;
  role: Role;
  /** Rôle créé qui remplace les droits de `role`. */
  roleCreeId: string | null;
  rolesAjoutes: Role[];
  rolesCreesAjoutes: string[];
  exceptions: DroitPersonneDto[];
  droits: DroitEcole[];
}

export interface DroitsEcoleDto {
  modules: { nom: string; droits: DroitEcoleDto[] }[];
  roles: RoleDroitsDto[];
  personnes: PersonneDroitsDto[];
}

export interface RoleCreeSaisieDto {
  nom: string;
  base: Role;
  droits: DroitEcole[];
}

export interface DroitPersonneSaisieDto {
  droit: DroitEcole;
  ouvert: boolean;
  jusquAu: string | null;
  motif: string;
}

/** Cocher un droit coche ceux qu'il suppose ; le décocher décoche ceux qui ne servent à rien sans lui. */
export function basculerDroit(choix: ReadonlySet<DroitEcole>, code: DroitEcole, tous: DroitEcoleDto[]): Set<DroitEcole> {
  const resultat = new Set(choix);
  const parCode = new Map(tous.map((d) => [d.code, d]));
  const ajouter = (c: DroitEcole): void => {
    resultat.add(c);
    parCode.get(c)?.suppose.forEach(ajouter);
  };
  const retirer = (c: DroitEcole): void => {
    resultat.delete(c);
    tous.filter((d) => resultat.has(d.code) && d.suppose.includes(c)).forEach((d) => retirer(d.code));
  };
  if (resultat.has(code)) retirer(code);
  else ajouter(code);
  return resultat;
}
