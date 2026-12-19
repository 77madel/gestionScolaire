/** Module université (système LMD) - miroir de LmdDto côté backend (/api/lmd). */
export type SessionExamen = 'NORMALE' | 'RATTRAPAGE';
export type RegleRattrapage = 'MEILLEURE_NOTE' | 'NOTE_RATTRAPAGE';
export type DecisionLmd = 'ADMIS' | 'ADMIS_CONDITIONNEL' | 'AJOURNE' | 'EN_ATTENTE';

export const LIBELLES_DECISION_LMD: Record<DecisionLmd, string> = {
  ADMIS: 'Admis',
  ADMIS_CONDITIONNEL: 'Admis avec dette de crédits',
  AJOURNE: 'Ajourné',
  EN_ATTENTE: 'En attente des notes',
};

export interface GroupeLmd {
  id: string;
  nom: string;
  niveauId: string;
}

export interface ParcoursLmd {
  id: string;
  domaine: string;
  mention: string;
  libelle: string;
  groupes: GroupeLmd[];
}

export interface EcueLmd {
  id: string;
  libelle: string;
  coefficient: number;
}

export interface UeLmd {
  id: string;
  code: string;
  libelle: string;
  credits: number;
  ecues: EcueLmd[];
}

export interface SemestreLmd {
  id: string;
  numero: number;
  code: string;
  niveauId: string;
  niveau: string;
  creditsTotal: number;
  ues: UeLmd[];
}

export interface LigneNoteLmd {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  groupe: string | null;
  valeur: number | null;
  saisieAutorisee: boolean;
}

export interface ResultatEcueLmd {
  ecueId: string;
  libelle: string;
  coefficient: number;
  noteNormale: number | null;
  noteRattrapage: number | null;
  noteRetenue: number | null;
}

export interface ResultatUeLmd {
  ueId: string;
  code: string;
  libelle: string;
  credits: number;
  moyenne: number | null;
  acquise: boolean;
  capitalisee: boolean;
  parCompensation: boolean;
  ecues: ResultatEcueLmd[];
}

export interface ResultatSemestreLmd {
  moyenne: number | null;
  creditsTotal: number;
  creditsAcquis: number;
  complet: boolean;
  valide: boolean;
  parCompensation: boolean;
  rattrapageOuvert: boolean;
  uesARattraper: string[];
  ues: ResultatUeLmd[];
}

export interface ResultatEtudiantLmd {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  groupe: string;
  resultat: ResultatSemestreLmd;
}

export interface ReleveLmd {
  etablissement: string;
  domaine: string;
  mention: string;
  parcours: string;
  semestre: string;
  niveau: string;
  anneeUniversitaire: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  lieuNaissance: string | null;
  resultat: ResultatSemestreLmd;
}

export interface ProgressionLmd {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  groupe: string;
  creditsAcquis: number;
  creditsTotal: number;
  decision: DecisionLmd;
  semestres: { semestre: string; creditsAcquis: number; creditsTotal: number; valide: boolean }[];
}

export interface ParametresLmd {
  seuilValidation: number;
  compensation: boolean;
  regleRattrapage: RegleRattrapage;
  detteCreditsMax: number;
}
