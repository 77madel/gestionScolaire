import { TypeDocument } from '../diplomes/diplomes.model';
import { Etiquette, LienGarant, MotifDepart, SITUATIONS, Situation, StatutInscription } from '../scolarite.model';

/** Miroirs de com.gestionscolaire.universite.web.DossierDtos (backend). */

export type EtatDossier = Situation | 'ARCHIVE';

export interface DossierResumeDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  situation: Situation;
  archive: boolean;
  /** Ceux de la dernière inscription. */
  formation: string | null;
  niveau: number | null;
  annee: string | null;
}

export interface PageDossiersDto {
  dossiers: DossierResumeDto[];
  total: number;
  pages: number;
}

export interface IdentiteDto {
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  lieuNaissance: string | null;
  sexe: 'M' | 'F' | null;
  nationalite: string | null;
  adresse: string | null;
  telephone: string | null;
  email: string | null;
}

export interface DossierDto {
  id: string;
  matricule: string;
  situation: Situation;
  archiveLe: string | null;
  photo: boolean;
  identite: IdentiteDto;
  compte: { login: string; email: string | null; ouvert: boolean; active: boolean } | null;
  garants: { nom: string; lien: LienGarant | null; telephone: string | null; email: string | null; compte: boolean }[];
  parcours: { candidature: string | null; diplome: string | null; numero: string | null; serie: string | null; annee: number | null; mention: string | null }[];
  inscriptions: { id: string; annee: string; formation: string; niveau: number; statut: StatutInscription; date: string }[];
  /** Null sans le droit de les voir. */
  departs: { type: 'SUSPENSION' | 'SORTIE'; motif: MotifDepart; dateEffet: string; retourPrevu: string | null; dateRetour: string | null; decision: string | null }[] | null;
  /** Matricules des dossiers réunis à celui-ci. */
  anciensMatricules: string[];
  /** Un changement d'identité demande une pièce. */
  pieceIdentite: boolean;
}

export interface DocumentDossierDto {
  type: TypeDocument;
  numero: string;
  diplome: string;
  annee: string;
  emisLe: string;
  remisLe: string | null;
}

export type IdentiteSaisieDto = Pick<IdentiteDto, 'nom' | 'prenom' | 'dateNaissance' | 'lieuNaissance' | 'sexe'> & { motif: string; pieceId: string | null };
export type ContactsSaisieDto = Pick<IdentiteDto, 'nationalite' | 'adresse' | 'telephone' | 'email'>;

export type ChampIdentite = 'NOM' | 'PRENOM' | 'DATE_NAISSANCE' | 'LIEU_NAISSANCE' | 'SEXE' | 'NATIONALITE' | 'ADRESSE' | 'TELEPHONE' | 'EMAIL';

export interface ModificationDto {
  le: string;
  champ: ChampIdentite;
  ancienne: string | null;
  nouvelle: string | null;
  motif: string | null;
  pieceId: string | null;
  piece: string | null;
  auteur: string | null;
}

// --- Pièces ---

export type EtatValidite = 'SANS_FIN' | 'VALABLE' | 'BIENTOT' | 'EXPIREE' | 'REMPLACEE';

export interface PieceDossierDto {
  id: string;
  libelle: string;
  nomFichier: string;
  valableJusquAu: string | null;
  etat: EtatValidite;
  deposeeLe: string;
  deposeePar: string | null;
  /** Déposée à l'admission : elle ne se change plus ici. */
  candidature: boolean;
}

export interface PieceARenouvelerDto {
  id: string;
  eleveId: string;
  matricule: string;
  etudiant: string;
  telephone: string | null;
  libelle: string;
  valableJusquAu: string;
  etat: EtatValidite;
  rappeleeLe: string | null;
}

// --- Sanctions ---

export type TypeSanction = 'AVERTISSEMENT' | 'BLAME' | 'ANNULATION_EPREUVE' | 'INTERDICTION_EXAMEN' | 'EXCLUSION_TEMPORAIRE' | 'EXCLUSION_DEFINITIVE' | 'AUTRE';

export interface SanctionSaisieDto {
  eleveId: string;
  type: TypeSanction | null;
  precision: string;
  instance: string;
  decideeLe: string;
  faits: string;
  decision: string;
  debut: string | null;
  fin: string | null;
}

export interface SanctionDto extends Omit<SanctionSaisieDto, 'type' | 'precision'> {
  id: string;
  matricule: string;
  etudiant: string;
  type: TypeSanction;
  precision: string | null;
  nomFichier: string | null;
  saisieLe: string;
  saisiePar: string | null;
  annuleeLe: string | null;
  annuleePar: string | null;
  annulationMotif: string | null;
}

// --- Doublons ---

export type StatutFusion = 'PROPOSEE' | 'REFUSEE' | 'FAITE' | 'ANNULEE';

export interface DossierCompareDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  telephone: string | null;
  inscriptions: string[];
  verse: number;
  compte: boolean;
}

export interface RessemblanceDto {
  premier: DossierCompareDto;
  second: DossierCompareDto;
  raisons: string[];
}

export interface FusionDto {
  id: string;
  statut: StatutFusion;
  gardeMatricule: string;
  doubleMatricule: string;
  doubleNom: string;
  /** Null quand le dossier n'est plus lisible. */
  garde: DossierCompareDto | null;
  doublon: DossierCompareDto | null;
  motif: string;
  proposeeLe: string;
  proposeePar: string | null;
  decideeLe: string | null;
  decideePar: string | null;
  decisionMotif: string | null;
}

export interface DoublonsDto {
  ressemblances: RessemblanceDto[];
  fusions: FusionDto[];
}

export interface FusionSaisieDto {
  gardeMatricule: string;
  doubleMatricule: string;
  motif: string;
}

// --- Archivage ---

export interface ArchivesDto {
  conservationAnnees: number;
  echus: { eleveId: string; matricule: string; nom: string; prenom: string; situation: Situation; derniereActivite: string }[];
  archives: { eleveId: string; matricule: string; nom: string; prenom: string; archiveLe: string; archivePar: string | null }[];
}

export interface ReglageDossierDto {
  pieceIdentite: boolean;
  alerteJours: number;
  conservationAnnees: number;
  /** Affichés sur la page publique « Données personnelles ». */
  responsableDonnees: string | null;
  contactDonnees: string | null;
  recepisseApdp: string | null;
  complementDonnees: string | null;
}

// --- Libellés ---

const badge = (couleur: string) => `badge-statut badge-statut--${couleur}`;

export const ARCHIVE: Etiquette = { libelle: 'Archivé', badge: badge('gris') };

export function etiquetteDossier(d: { situation: Situation; archive: boolean }): Etiquette {
  return d.archive ? ARCHIVE : SITUATIONS[d.situation];
}

export const ETATS_VALIDITE: Record<EtatValidite, Etiquette> = {
  SANS_FIN: { libelle: "N'expire pas", badge: badge('gris') },
  VALABLE: { libelle: 'Valable', badge: badge('vert') },
  BIENTOT: { libelle: 'Expire bientôt', badge: badge('orange') },
  EXPIREE: { libelle: 'Expirée', badge: badge('rouge') },
  REMPLACEE: { libelle: 'Remplacée', badge: badge('gris') },
};

export const CHAMPS_IDENTITE: Record<ChampIdentite, string> = {
  NOM: 'Nom',
  PRENOM: 'Prénom',
  DATE_NAISSANCE: 'Date de naissance',
  LIEU_NAISSANCE: 'Lieu de naissance',
  SEXE: 'Sexe',
  NATIONALITE: 'Nationalité',
  ADRESSE: 'Adresse',
  TELEPHONE: 'Téléphone',
  EMAIL: 'E-mail',
};

export const TYPES_SANCTION: Record<TypeSanction, string> = {
  AVERTISSEMENT: 'Avertissement',
  BLAME: 'Blâme',
  ANNULATION_EPREUVE: "Annulation d'une épreuve",
  INTERDICTION_EXAMEN: "Interdiction de passer l'examen",
  EXCLUSION_TEMPORAIRE: 'Exclusion temporaire',
  EXCLUSION_DEFINITIVE: 'Exclusion définitive',
  AUTRE: 'Autre sanction',
};

/** Sanctions qui ont un début et une fin. */
export function aDesDates(type: TypeSanction | null): boolean {
  return type === 'INTERDICTION_EXAMEN' || type === 'EXCLUSION_TEMPORAIRE';
}

export const STATUTS_FUSION: Record<StatutFusion, Etiquette> = {
  PROPOSEE: { libelle: 'À décider', badge: badge('orange') },
  REFUSEE: { libelle: 'Refusée', badge: badge('gris') },
  FAITE: { libelle: 'Réunis', badge: badge('vert') },
  ANNULEE: { libelle: 'Séparés', badge: badge('gris') },
};

/** Le dossier qui a le plus d'inscriptions est gardé ; à égalité, celui qui a payé, puis le plus ancien matricule. */
export function ordreConseille(r: RessemblanceDto): [DossierCompareDto, DossierCompareDto] {
  const { premier: a, second: b } = r;
  const ecart = b.inscriptions.length - a.inscriptions.length || b.verse - a.verse || a.matricule.localeCompare(b.matricule);
  return ecart > 0 ? [b, a] : [a, b];
}
