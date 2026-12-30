import { Role } from '../../core/models/api/enums';

export interface ReglageSecuriteDto {
  roles: Role[];
  /** Les membres d'un jury y sont soumis quel que soit leur rôle. */
  jurys: boolean;
}

export interface CompteDoubleDto {
  id: string;
  nom: string;
  login: string;
  role: Role;
  /** Null tant que le compte n'a pas relié son téléphone. */
  activeeLe: string | null;
  codesSecours: number;
}

export interface ExecutionDto {
  date: string | null;
  reussie: boolean;
}

export interface SecuriteDto {
  reglage: ReglageSecuriteDto;
  comptes: CompteDoubleDto[];
  administrateurs: number;
  sauvegarde: ExecutionDto;
  sauvegardeEnRetard: boolean;
  essaiRestauration: ExecutionDto;
}

export interface SessionDto {
  utilisateurId: string;
  nom: string;
  login: string;
  role: Role;
  ouverteLe: string | null;
  adresse: string | null;
  appareil: string | null;
  moi: boolean;
}

export interface LigneJournalDto {
  date: string;
  auteur: string;
  login: string | null;
  action: string;
  objet: string;
  avant: string | null;
  apres: string | null;
  adresse: string | null;
}

export interface JournalDto {
  lignes: LigneJournalDto[];
  total: number;
  page: number;
  pages: number;
}

export interface FiltreJournal {
  du: string;
  au: string;
  action: string;
  recherche: string;
}

export const ROLES_DU_PERSONNEL: { role: Role; nom: string }[] = [
  { role: Role.ADMINISTRATEUR, nom: 'Direction (administrateurs)' },
  { role: Role.SECRETARIAT, nom: 'Scolarité (inscriptions et paiements)' },
  { role: Role.RESPONSABLE_PEDAGOGIQUE, nom: 'Responsables pédagogiques' },
  { role: Role.ENSEIGNANT, nom: 'Enseignants' },
  { role: Role.BIBLIOTHECAIRE, nom: 'Bibliothécaires' },
];

/** Rôles du personnel d'une école à qui demander un code. */
export const ROLES_D_ECOLE: { role: Role; nom: string }[] = [
  { role: Role.ADMINISTRATEUR, nom: 'Direction (administrateurs)' },
  { role: Role.ECONOME, nom: 'Économe (frais et dépenses)' },
  { role: Role.SECRETARIAT, nom: 'Secrétariat (inscriptions et encaissements)' },
  { role: Role.RESPONSABLE_PEDAGOGIQUE, nom: 'Responsables pédagogiques' },
  { role: Role.SURVEILLANCE, nom: 'Surveillance' },
  { role: Role.ENSEIGNANT, nom: 'Enseignants' },
];

const NOMS_ROLES: Record<Role, string> = {
  [Role.ADMINISTRATEUR]: 'Direction',
  [Role.SECRETARIAT]: 'Scolarité',
  [Role.RESPONSABLE_PEDAGOGIQUE]: 'Responsable pédagogique',
  [Role.SURVEILLANCE]: 'Surveillance',
  [Role.ECONOME]: 'Économe',
  [Role.ENSEIGNANT]: 'Enseignant',
  [Role.BIBLIOTHECAIRE]: 'Bibliothécaire',
  [Role.ELEVE]: 'Étudiant',
  [Role.PARENT]: 'Garant',
  [Role.SUPER_ADMIN]: 'Plateforme',
};

export function nomRole(role: Role): string {
  return NOMS_ROLES[role] ?? role;
}

/** Mots du journal qui s'écrivent avec un accent ou en sigle. */
const MOTS: Record<string, string> = {
  acces: 'accès', acceptee: 'acceptée', activee: 'activée', annee: 'année', bibliotheque: 'bibliothèque', bloquee: 'bloquée', cloture: 'clôture',
  controle: 'contrôle', defaut: 'défaut', competences: 'compétences', creation: 'création', decision: 'décision', decisions: 'décisions', declaration: 'déclaration', depot: 'dépôt',
  derogation: 'dérogation', desactivation: 'désactivation', diplomes: 'diplômes', ec: 'EC', ecart: 'écart', echeancier: 'échéancier',
  echouee: 'échouée', edition: 'édition', eleve: 'étudiant', enquete: 'enquête', etablissement: 'établissement', etat: 'état', etudiant: 'étudiant',
  evaluation: 'évaluation', ferie: 'férié', impayes: 'impayés', indisponibilite: 'indisponibilité', levee: 'levée', memoire: 'mémoire',
  modele: 'modèle', nationalite: 'nationalité', piece: 'pièce', presence: 'présence', pret: 'prêt', pv: 'PV', pvs: 'PV', reactivation: 'réactivation',
  recu: 'reçu', refuse: 'refusé', refusee: 'refusée', reglage: 'réglage', regle: 'règle', regles: 'règles', reinitialisee: 'réinitialisée',
  reinscription: 'réinscription', reintegration: 'réintégration', releve: 'relevé', remontee: 'remontée', reouverture: 'réouverture', repartition: 'répartition',
  resultats: 'résultats', retire: 'retiré', reussie: 'réussie', role: 'rôle', scolarite: 'scolarité', seance: 'séance', securite: 'sécurité', signe: 'signé',
  theme: 'thème', ue: 'UE', unite: 'unité',
};

/** « DEPOT_MEMOIRE » ou « ReglageFinance », tels que le journal les garde, en français lisible. */
export function lisible(code: string, ecole = false): string {
  const mots = code.replace(/([a-z])([A-Z])/g, '$1_$2').toLowerCase().split('_').map((m) => (ecole && m === 'eleve' ? 'élève' : MOTS[m] ?? m));
  const texte = mots.join(' ');
  return texte.charAt(0).toUpperCase() + texte.slice(1);
}
