export type GenreMemoire = 'MEMOIRE' | 'PROJET' | 'RAPPORT_STAGE';
export type StatutMemoire = 'PROPOSE' | 'REFUSE' | 'VALIDE' | 'AUTORISE' | 'SOUTENU';
export type FonctionJury = 'PRESIDENT' | 'RAPPORTEUR' | 'EXAMINATEUR';
export type Diffusion = 'LIBRE' | 'SUR_PLACE' | 'CONFIDENTIEL';
export type PartieConvention = 'ETUDIANT' | 'ENTREPRISE' | 'UNIVERSITE';

export const GENRES: Record<GenreMemoire, string> = { MEMOIRE: 'Mémoire', PROJET: 'Projet', RAPPORT_STAGE: 'Rapport de stage' };

export const STATUTS_MEMOIRE: Record<StatutMemoire, { libelle: string; badge: string }> = {
  PROPOSE: { libelle: 'Thème à valider', badge: 'badge-statut badge-statut--orange' },
  REFUSE: { libelle: 'Thème refusé', badge: 'badge-statut badge-statut--rouge' },
  VALIDE: { libelle: 'En préparation', badge: 'badge-statut badge-statut--bleu' },
  AUTORISE: { libelle: 'Soutenance autorisée', badge: 'badge-statut badge-statut--bleu' },
  SOUTENU: { libelle: 'Soutenu', badge: 'badge-statut badge-statut--vert' },
};

export const FONCTIONS: Record<FonctionJury, string> = { PRESIDENT: 'Président', RAPPORTEUR: 'Rapporteur', EXAMINATEUR: 'Examinateur' };

export const DIFFUSIONS: Record<Diffusion, string> = {
  LIBRE: 'Lecture et téléchargement permis',
  SUR_PLACE: 'Lecture à la bibliothèque seulement',
  CONFIDENTIEL: 'Confidentiel, pas de téléchargement',
};

export interface ReglageStageDto {
  plafond: number;
  ressemblance: number;
  avisExige: boolean;
  creditsExiges: boolean;
  creditsManquants: number;
  fraisExiges: boolean;
  juryMinimum: number;
  convention: string;
  mots: string[];
}

export interface EntrepriseSaisie {
  nom: string;
  secteur: string | null;
  adresse: string;
  representant: string;
  telephone: string | null;
  email: string | null;
}

export interface EntrepriseDto extends EntrepriseSaisie {
  id: string;
  archivee: boolean;
  stages: number;
}

export interface StageDto {
  id: string;
  numero: string;
  matricule: string;
  etudiant: string;
  formation: string;
  entrepriseId: string;
  entreprise: string;
  encadreurId: string | null;
  encadreur: string | null;
  sujet: string;
  debut: string;
  fin: string;
  maitre: string;
  maitreTelephone: string | null;
  signeEtudiant: string | null;
  signeEntreprise: string | null;
  signeUniversite: string | null;
  signee: boolean;
  nomFichier: string | null;
  annuleLe: string | null;
  motifAnnulation: string | null;
}

export interface StageSaisie {
  anneeId: string;
  matricule: string;
  entrepriseId: string | null;
  encadreurId: string | null;
  sujet: string;
  debut: string;
  fin: string;
  maitre: string;
  maitreTelephone: string | null;
}

/** encadres : étudiants déjà confiés à cet enseignant dans l'année. */
export interface EncadreurDto {
  id: string;
  nom: string;
  encadres: number;
}

export interface StagesDto {
  stages: StageDto[];
  entreprises: EntrepriseDto[];
  encadreurs: EncadreurDto[];
}

export interface MembreDto {
  fonction: FonctionJury;
  enseignantId: string | null;
  nom: string | null;
}

export interface SoutenanceDto {
  salleId: string;
  salle: string;
  debut: string;
  fin: string;
  jury: MembreDto[];
  note: number | null;
  mention: string | null;
  observations: string | null;
  numero: string | null;
  noteLe: string | null;
}

export interface MemoireDto {
  id: string;
  matricule: string;
  etudiant: string;
  anneeId: string;
  annee: string;
  formation: string;
  genre: GenreMemoire;
  theme: string;
  resume: string;
  directeurSouhaiteId: string | null;
  directeurSouhaite: string | null;
  statut: StatutMemoire;
  proposeLe: string;
  decisionMotif: string | null;
  ecId: string | null;
  ec: string | null;
  directeurId: string | null;
  directeur: string | null;
  avis: { favorable: boolean; commentaire: string | null; version: number; le: string } | null;
  autoriseLe: string | null;
  derogation: string | null;
  soutenance: SoutenanceDto | null;
  diffusion: Diffusion | null;
  accordLe: string | null;
  transmisLe: string | null;
}

export interface VersionDto {
  id: string;
  numero: number;
  nomFichier: string;
  commentaire: string | null;
  deposeeLe: string;
  finale: boolean;
}

export interface MemoireDetailDto {
  memoire: MemoireDto;
  proches: { theme: string; annee: string; etudiant: string | null; ressemblance: number }[];
  rendezVous: { id: string; jour: string; compteRendu: string; prochain: string | null; par: string | null }[];
  versions: VersionDto[];
  conditions: { libelle: string; remplie: boolean; detail: string }[];
  droits: { decider: boolean; encadrer: boolean; autoriser: boolean; deroger: boolean; planifier: boolean; noter: boolean; transmettre: boolean };
}

export interface ChoixMemoireDto {
  cours: { id: string; intitule: string; propose: boolean }[];
  encadreurs: EncadreurDto[];
  plafond: number;
  salles: { id: string; nom: string }[];
  juryMinimum: number;
}

export interface SoutenanceSaisie {
  salleId: string | null;
  jour: string;
  debut: string;
  fin: string;
  jury: MembreDto[];
}

export interface ThemeSaisie {
  genre: GenreMemoire;
  theme: string;
  resume: string;
  directeurSouhaiteId: string | null;
}

export interface MonMemoireDto {
  peutProposer: boolean;
  dossier: MemoireDetailDto | null;
  stages: StageDto[];
  encadreurs: EncadreurDto[];
}

export const SIGNATURES: { partie: PartieConvention; libelle: string; champ: 'signeEtudiant' | 'signeEntreprise' | 'signeUniversite' }[] = [
  { partie: 'ETUDIANT', libelle: 'Étudiant', champ: 'signeEtudiant' },
  { partie: 'ENTREPRISE', libelle: 'Entreprise', champ: 'signeEntreprise' },
  { partie: 'UNIVERSITE', libelle: 'Université', champ: 'signeUniversite' },
];

export function etatStage(s: StageDto): { libelle: string; badge: string } {
  if (s.annuleLe) return { libelle: 'Annulé', badge: 'badge-statut badge-statut--gris' };
  if (s.signee) return { libelle: 'Convention signée', badge: 'badge-statut badge-statut--vert' };
  const restent = SIGNATURES.filter((x) => !s[x.champ]).length;
  return { libelle: restent === 1 ? '1 signature attendue' : `${restent} signatures attendues`, badge: 'badge-statut badge-statut--orange' };
}

/** Le jury déjà fixé, ou un jury à remplir : un président, puis le directeur du mémoire. */
export function soutenanceASaisir(m: MemoireDto, juryMinimum: number): SoutenanceSaisie {
  const s = m.soutenance;
  if (s) {
    return { salleId: s.salleId, jour: s.debut.slice(0, 10), debut: s.debut.slice(11, 16), fin: s.fin.slice(11, 16),
      jury: s.jury.map((x) => ({ ...x, nom: x.enseignantId ? null : x.nom })) };
  }
  const jury: MembreDto[] = [{ fonction: 'PRESIDENT', enseignantId: null, nom: null }];
  if (juryMinimum > 1) jury.push({ fonction: 'RAPPORTEUR', enseignantId: m.directeurId, nom: null });
  while (jury.length < juryMinimum) jury.push({ fonction: 'EXAMINATEUR', enseignantId: null, nom: null });
  return { salleId: null, jour: '', debut: '', fin: '', jury };
}

/** Ce qui empêche d'enregistrer la soutenance ; vide si elle est complète. */
export function erreurSoutenance(s: SoutenanceSaisie, juryMinimum: number): string {
  if (!s.salleId || !s.jour || !s.debut || !s.fin) return 'Choisissez la salle, le jour et les heures.';
  if (s.fin <= s.debut) return 'La soutenance doit finir après son début.';
  if (s.jury.length < juryMinimum) return `Le jury compte au moins ${juryMinimum} membres.`;
  if (s.jury.filter((m) => m.fonction === 'PRESIDENT').length !== 1) return 'Le jury a un président, et un seul.';
  if (s.jury.some((m) => !m.enseignantId && !m.nom?.trim())) return 'Un membre du jury n’est pas choisi.';
  const ids = s.jury.map((m) => m.enseignantId).filter((id) => id);
  return new Set(ids).size < ids.length ? 'Un enseignant est choisi deux fois.' : '';
}
