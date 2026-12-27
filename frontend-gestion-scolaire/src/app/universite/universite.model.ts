import { ReglesEvaluationDto } from './evaluations/evaluations.model';

/** Miroir de com.gestionscolaire.universite.web.UniversiteDto (backend). */
export type TypeUnite = 'FACULTE' | 'INSTITUT' | 'ECOLE' | 'DEPARTEMENT';
export type Diplome = 'LICENCE' | 'LICENCE_PRO' | 'MASTER' | 'DOCTORAT' | 'AUTRE';
export type StatutMaquette = 'BROUILLON' | 'SOUMISE' | 'VALIDEE' | 'ARCHIVEE';
export type NatureUe = 'FONDAMENTALE' | 'TRANSVERSALE' | 'OPTIONNELLE' | 'LIBRE';

export interface UniteDto {
  id?: string;
  parentId: string | null;
  type: TypeUnite;
  code: string;
  intitule: string;
  archivee: boolean;
}

export interface FormationDto {
  id?: string;
  uniteId: string;
  uniteIntitule?: string;
  code: string;
  intitule: string;
  diplome: Diplome;
  domaine: string | null;
  mention: string | null;
  specialite: string | null;
  nombreSemestres: number;
  archivee: boolean;
}

export interface MaquetteResumeDto {
  id: string;
  formationId: string;
  formationCode: string;
  formationIntitule: string;
  version: number;
  promotion: string;
  statut: StatutMaquette;
}

export interface ReglesDto {
  promotion: string;
  evaluation: ReglesEvaluationDto;
}

export interface UeDto {
  id?: string;
  semestre: number;
  code: string;
  intitule: string;
  nature: NatureUe;
  credits: number;
  groupeOption: string | null;
  /** UE d'un semestre précédent à avoir acquises. */
  prerequis: string[];
}

export interface EcDto {
  id?: string;
  code: string;
  intitule: string;
  coefficient: number;
  heuresCm: number;
  heuresTd: number;
  heuresTp: number;
  heuresTpe: number;
  /** Part du contrôle continu propre à cet EC, en %. Absente : celle de la maquette. */
  poidsControleContinu: number | null;
  /** Son programme détaillé est écrit. */
  syllabus?: boolean;
}

export interface UeDetailDto {
  ue: UeDto;
  ecs: EcDto[];
  heuresTotal: number;
}

export interface SemestreDto {
  numero: number;
  credits: number;
  heuresTotal: number;
  ues: UeDetailDto[];
}

export interface MaquetteDto {
  id: string;
  formation: FormationDto;
  version: number;
  statut: StatutMaquette;
  regles: ReglesDto;
  semestres: SemestreDto[];
  creditsTotal: number;
  heuresTotal: number;
  /** Ce qui empêche encore de publier la maquette ; vide si elle est conforme. */
  anomalies: string[];
  soumisePar: string | null;
  soumiseLe: string | null;
  valideePar: string | null;
  valideeLe: string | null;
  motifRetour: string | null;
}

export interface TableauBordUniversiteDto {
  universite: string;
  anneeAcademique: string | null;
  etudiantsActifs: number;
  enseignants: number;
  facultes: number;
  departements: number;
  formations: number;
  maquettesValidees: number;
  maquettesBrouillon: number;
  formationsParDiplome: { diplome: Diplome; nombre: number }[];
  maquettesAValider: MaquetteResumeDto[];
  formationsSansMaquetteValidee: FormationDto[];
  candidaturesAExaminer: number;
  inscriptionsEnAttente: number;
  /** Cartes de l'année courante à éditer ou à refaire. */
  cartesAImprimer: number;
}

export const LIBELLES_TYPE_UNITE: Record<TypeUnite, string> = {
  FACULTE: 'Faculté',
  INSTITUT: 'Institut',
  ECOLE: 'École',
  DEPARTEMENT: 'Département',
};

export const LIBELLES_DIPLOME: Record<Diplome, string> = {
  LICENCE: 'Licence',
  LICENCE_PRO: 'Licence professionnelle',
  MASTER: 'Master',
  DOCTORAT: 'Doctorat',
  AUTRE: 'Autre',
};

/** Nombre de semestres proposé à la création, modifiable. */
export const SEMESTRES_PAR_DIPLOME: Record<Diplome, number> = {
  LICENCE: 6,
  LICENCE_PRO: 6,
  MASTER: 4,
  DOCTORAT: 6,
  AUTRE: 2,
};

export const LIBELLES_NATURE_UE: Record<NatureUe, string> = {
  FONDAMENTALE: 'Fondamentale',
  TRANSVERSALE: 'Transversale',
  OPTIONNELLE: 'Optionnelle',
  LIBRE: 'Libre',
};

export const STATUTS_MAQUETTE: Record<StatutMaquette, { libelle: string; badge: string }> = {
  BROUILLON: { libelle: 'Brouillon', badge: 'badge-statut badge-statut--gris' },
  SOUMISE: { libelle: 'À valider', badge: 'badge-statut badge-statut--orange' },
  VALIDEE: { libelle: 'Validée', badge: 'badge-statut badge-statut--vert' },
  ARCHIVEE: { libelle: 'Archivée', badge: 'badge-statut badge-statut--gris' },
};
