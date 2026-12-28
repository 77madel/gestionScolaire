/** Miroir de com.gestionscolaire.universite.web.ScolariteDto (backend). Dates au format AAAA-MM-JJ, montants en FCFA. */
import type { CompteDto, EcheanceDto, OperationDto, RemiseDto } from './finances/finances.model';

export type EtatAnnee = 'PREPARATION' | 'OUVERTE' | 'CLOTUREE';
export type TypePeriode = 'COURS' | 'SESSION_NORMALE' | 'RATTRAPAGE';
export type TypeGroupe = 'CM' | 'TD' | 'TP';
export type StatutCandidature = 'BROUILLON' | 'SOUMISE' | 'ADMISE' | 'LISTE_ATTENTE' | 'REFUSEE';
export type EtatPiece = 'DEPOSEE' | 'CONFORME' | 'REJETEE';
export type LienGarant = 'PERE' | 'MERE' | 'TUTEUR_LEGAL' | 'CONJOINT' | 'AUTRE';
export type TypeInscription = 'ADMISSION' | 'PASSAGE' | 'REDOUBLEMENT' | 'EQUIVALENCE' | 'REPRISE';
export type StatutInscription = 'EN_ATTENTE' | 'VALIDEE' | 'ANNULEE';

export interface AnneeSaisieDto {
  libelle: string;
  dateDebut: string;
  dateFin: string;
}

export interface AnneeDto extends AnneeSaisieDto {
  id: string;
  etat: EtatAnnee;
  /** Année affichée par défaut dans les écrans communs ; plusieurs années peuvent être ouvertes. */
  courante: boolean;
}

export interface PeriodeDto {
  semestre: number;
  type: TypePeriode;
  debut: string;
  fin: string;
}

export interface CalendrierDto {
  /** Absent : calendrier commun. */
  formationId: string | null;
  formationIntitule: string | null;
  periodes: PeriodeDto[];
}

export interface AnneeDetailDto {
  annee: AnneeDto;
  calendriers: CalendrierDto[];
  /** Bloquent l'ouverture. */
  manques: string[];
  avertissements: string[];
}

export interface TarifDto {
  formationId: string;
  niveau: number;
  montant: number;
  minimum: number;
  /** Statut de l'étudiant auquel ces frais s'appliquent. */
  statut: string;
}

export interface GroupeDto {
  id: string;
  anneeId: string;
  formationId: string;
  semestre: number;
  type: TypeGroupe;
  code: string;
  capacite: number;
  effectif: number;
}

export type GroupeSaisieDto = Omit<GroupeDto, 'id' | 'effectif'> & { id?: string };

export interface MembreDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  derogation: string | null;
}

export interface GroupeDetailDto {
  groupe: GroupeDto;
  membres: MembreDto[];
  sansGroupe: MembreDto[];
}

export interface PieceDemandeeDto {
  id?: string;
  intitule: string;
  obligatoire: boolean;
}

export interface CampagneSaisieDto {
  id?: string;
  anneeId: string;
  formationId: string;
  niveau: number;
  debut: string;
  fin: string;
  capacite: number;
  pieces: PieceDemandeeDto[];
  /** Visible du public, qui y dépose ses candidatures. */
  enLigne: boolean;
  classement: ClassementDto;
}

/** Part de chaque critère dans le classement des candidats ; le total fait 100. */
export interface ClassementDto {
  moyenne: number;
  mention: number;
  serie: number;
  anciennete: number;
  /** Séparées par des virgules. */
  seriesPreferees: string | null;
}

export function totalClassement(c: ClassementDto): number {
  return (c.moyenne || 0) + (c.mention || 0) + (c.serie || 0) + (c.anciennete || 0);
}

export interface CampagneDto extends CampagneSaisieDto {
  id: string;
  formationIntitule: string;
  ouverte: boolean;
  brouillons: number;
  aExaminer: number;
  admis: number;
  listeAttente: number;
  refuses: number;
}

export interface CandidatureSaisieDto {
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  lieuNaissance: string | null;
  sexe: 'M' | 'F' | null;
  nationalite: string | null;
  telephone: string | null;
  email: string | null;
  adresse: string | null;
  garantNom: string | null;
  garantLien: LienGarant | null;
  garantTelephone: string | null;
  diplome: string | null;
  diplomeNumero: string | null;
  diplomeSerie: string | null;
  diplomeAnnee: number | null;
  diplomeMention: string | null;
  diplomeMoyenne: number | null;
  matriculeExistant: string | null;
}

/** Rien n'est présélectionné : une valeur sensible non saisie doit rester vide (PR-06). */
export const DOSSIER_VIDE: CandidatureSaisieDto = {
  nom: '', prenom: '', dateNaissance: null, lieuNaissance: null, sexe: null, nationalite: null, telephone: null, email: null,
  adresse: null, garantNom: null, garantLien: null, garantTelephone: null, diplome: null, diplomeNumero: null, diplomeSerie: null,
  diplomeAnnee: null, diplomeMention: null, diplomeMoyenne: null, matriculeExistant: null,
};

/** Un champ effacé s'envoie comme une valeur absente. */
export function sansVides(dossier: CandidatureSaisieDto): CandidatureSaisieDto {
  return Object.fromEntries(Object.entries(dossier).map(([cle, valeur]) => [cle, valeur === '' ? null : valeur])) as unknown as CandidatureSaisieDto;
}

/** Numéro et code d'accès d'un dossier en ligne ; le serveur ne redonne jamais le code. */
export interface AccesCandidatDto {
  numero: string;
  code: string;
}

export interface CandidatureResumeDto {
  id: string;
  numero: string;
  nom: string;
  prenom: string;
  telephone: string | null;
  diplomeMoyenne: number | null;
  diplomeMention: string | null;
  statut: StatutCandidature;
  inscrit: boolean;
  enLigne: boolean;
  /** Les ex æquo ont le même rang. */
  rang: number;
  points: number;
  /** Détail des points, critère par critère. */
  calcul: string[];
}

export interface PieceDeposeeDto {
  pieceId: string;
  intitule: string;
  obligatoire: boolean;
  nomFichier: string | null;
  etat: EtatPiece | null;
  motif: string | null;
}

export interface CandidatureDto {
  id: string;
  numero: string;
  statut: StatutCandidature;
  campagne: CampagneDto;
  dossier: CandidatureSaisieDto;
  pieces: PieceDeposeeDto[];
  manques: string[];
  saisiePar: string | null;
  decideePar: string | null;
  decideeLe: string | null;
  motifDecision: string | null;
  equivalence: string | null;
  creditsReconnus: number | null;
  notifieeLe: string | null;
  inscriptionId: string | null;
  enLigne: boolean;
  doublons: DoublonDto[];
}

export interface DoublonDto {
  origine: 'CANDIDATURE' | 'ETUDIANT';
  reference: string;
  nom: string;
  prenom: string;
  dateNaissance: string | null;
  telephone: string | null;
}

export interface DecisionDto {
  decision: 'ADMISE' | 'LISTE_ATTENTE' | 'REFUSEE';
  motif: string | null;
  equivalence: string | null;
  creditsReconnus: number | null;
}

export interface ReinscriptionDto {
  matricule: string;
  anneeId: string;
  formationId: string;
  niveau: number;
  justification: string;
  equivalence: boolean;
}

/** Présence de l'étudiant à l'université, distincte de l'état de son inscription. */
export type Situation = 'PRESENT' | 'SUSPENDU' | 'SORTI';

export interface InscriptionResumeDto {
  id: string;
  formationId: string;
  formationIntitule: string;
  niveau: number;
  matricule: string;
  nom: string;
  prenom: string;
  type: TypeInscription;
  statut: StatutInscription;
  statutTarif: string;
  compte: CompteDto;
  situation: Situation;
}

export interface UeSuivieDto {
  ueId: string;
  code: string;
  intitule: string;
  credits: number;
  obligatoire: boolean;
  groupeOption: string | null;
  suivie: boolean;
  /** Une décision la lui reconnaît : il ne la suit pas. */
  reconnue: boolean;
  prerequis: PrerequisManquantDto[];
}

export interface PrerequisManquantDto {
  code: string;
  intitule: string;
  semestre: number;
  etat: 'NON_ACQUISE' | 'INCONNUE' | 'EN_COURS';
}

export const PREREQUIS: Record<PrerequisManquantDto['etat'], { libelle: string; badge: string }> = {
  NON_ACQUISE: { libelle: 'Prérequis non acquis', badge: 'badge-statut badge-statut--rouge' },
  INCONNUE: { libelle: 'Prérequis à vérifier', badge: 'badge-statut badge-statut--orange' },
  EN_COURS: { libelle: 'Prérequis suivi cette année', badge: 'badge-statut badge-statut--gris' },
};

export interface SemestreSuiviDto {
  numero: number;
  credits: number;
  creditsAttendus: number;
  ues: UeSuivieDto[];
}

export interface InscriptionDto extends InscriptionResumeDto {
  annee: string;
  anneeFin: string;
  anneeId: string;
  promotionMaquette: string;
  eleveId: string;
  dateNaissance: string;
  telephone: string | null;
  email: string | null;
  candidatureId: string | null;
  dateInscription: string;
  justification: string | null;
  minimum: number;
  derogationMotif: string | null;
  derogationEcheance: string | null;
  derogationPar: string | null;
  valideePar: string | null;
  valideeLe: string | null;
  motifAnnulation: string | null;
  /** Trop-perçu sur une autre inscription du même étudiant, à reporter ici. */
  avanceAilleurs: number;
  echeancierPersonnel: boolean;
  echeances: EcheanceDto[];
  versements: OperationDto[];
  remises: RemiseDto[];
  semestres: SemestreSuiviDto[];
  groupes: GroupeDto[];
  nationalite: string | null;
  prerequisBloquants: boolean;
  /** Autorisation de suivre des UE sans leurs prérequis. */
  prerequisMotif: string | null;
  prerequisLe: string | null;
  prerequisPar: string | null;
}

export type Etiquette = { libelle: string; badge: string };
const badge = (couleur: string): string => `badge-statut badge-statut--${couleur}`;

export const ETATS_ANNEE: Record<EtatAnnee, Etiquette> = {
  PREPARATION: { libelle: 'En préparation', badge: badge('orange') },
  OUVERTE: { libelle: 'Ouverte', badge: badge('vert') },
  CLOTUREE: { libelle: 'Clôturée', badge: badge('gris') },
};

export const LIBELLES_PERIODE: Record<TypePeriode, string> = {
  COURS: 'Cours',
  SESSION_NORMALE: 'Session normale',
  RATTRAPAGE: 'Rattrapage',
};

export const STATUTS_CANDIDATURE: Record<StatutCandidature, Etiquette> = {
  BROUILLON: { libelle: 'Brouillon', badge: badge('gris') },
  SOUMISE: { libelle: 'À examiner', badge: badge('orange') },
  ADMISE: { libelle: 'Admis', badge: badge('vert') },
  LISTE_ATTENTE: { libelle: "Liste d'attente", badge: badge('orange') },
  REFUSEE: { libelle: 'Refusé', badge: badge('rouge') },
};

export const ETATS_PIECE: Record<EtatPiece, Etiquette> = {
  DEPOSEE: { libelle: 'À contrôler', badge: badge('orange') },
  CONFORME: { libelle: 'Conforme', badge: badge('vert') },
  REJETEE: { libelle: 'Rejetée', badge: badge('rouge') },
};

export const LIBELLES_LIEN_GARANT: Record<LienGarant, string> = {
  PERE: 'Père',
  MERE: 'Mère',
  TUTEUR_LEGAL: 'Tuteur légal',
  CONJOINT: 'Conjoint',
  AUTRE: 'Autre',
};

export const LIBELLES_TYPE_INSCRIPTION: Record<TypeInscription, string> = {
  ADMISSION: 'Première inscription',
  PASSAGE: 'Passage',
  REDOUBLEMENT: 'Redoublement',
  EQUIVALENCE: 'Équivalence',
  REPRISE: 'Étudiant déjà présent',
};

export const STATUTS_INSCRIPTION: Record<StatutInscription, Etiquette> = {
  EN_ATTENTE: { libelle: 'En attente', badge: badge('orange') },
  VALIDEE: { libelle: 'Validée', badge: badge('vert') },
  ANNULEE: { libelle: 'Annulée', badge: badge('gris') },
};

export const SITUATIONS: Record<Situation, Etiquette> = {
  PRESENT: { libelle: 'Présent', badge: badge('vert') },
  SUSPENDU: { libelle: 'Suspendu', badge: badge('orange') },
  SORTI: { libelle: 'Sorti', badge: badge('rouge') },
};

/** Années d'études d'une formation : 1, 2, 3... (deux semestres par année). */
export function niveauxDe(nombreSemestres: number): number[] {
  return Array.from({ length: Math.ceil(nombreSemestres / 2) }, (_, i) => i + 1);
}

// --- Import de classeurs ---

export interface LigneImportDto {
  numero: number;
  libelle: string;
  /** Raison du rejet ; null si la ligne est acceptée. */
  motif: string | null;
}

export interface RapportImportDto {
  importId: string | null;
  acceptees: number;
  rejetees: number;
  lignes: LigneImportDto[];
}

export interface LotImportDto {
  id: string;
  fichier: string;
  lignes: number;
  importePar: string | null;
  importeLe: string;
}

/** Où importer : une campagne pour des candidats, une année pour des inscriptions. */
export type CibleImport = { type: 'candidats'; campagne: string } | { type: 'inscriptions'; annee: string };

// --- Réinscription en ligne ---

/** Étudiant de l'année précédente ; tout est null à partir de reinscriptionId tant que rien n'est décidé. */
export interface AttenduDto {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  formationId: string;
  formationIntitule: string;
  dernierNiveau: number;
  derniereAnnee: string;
  derniereAnneeDuCycle: boolean;
  reinscriptionId: string | null;
  niveau: number | null;
  decision: string | null;
  limite: string | null;
  codeRemis: boolean;
  confirmee: boolean;
  inscriptionId: string | null;
  statutInscription: StatutInscription | null;
}

export interface AutorisationDto {
  anneeId: string;
  /** Année suivante ; sinon redoublement. */
  passage: boolean;
  decision: string;
  limite: string;
  etudiants: { eleveId: string; formationId: string }[];
}

export type SuiviCarte = 'A_IMPRIMER' | 'A_REIMPRIMER' | 'PERDUE' | 'IMPRIMEE';

/** Une inscription validée et sa dernière carte. */
export interface CarteDto {
  inscriptionId: string;
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  formationId: string;
  formationIntitule: string;
  niveau: number;
  photo: boolean;
  suivi: SuiviCarte;
  version: number | null;
  code: string | null;
  editeeLe: string | null;
}

/** Une page des inscriptions qui répondent aux filtres. */
export interface InscriptionsDto {
  total: number;
  lignes: InscriptionResumeDto[];
}

export interface CartesDto {
  /** Début de l'adresse ouverte par le QR code, à compléter par le code de la carte. */
  adresse: string;
  photoExigee: boolean;
  /** Intitulé des formations de l'année, par identifiant. */
  formations: Record<string, string>;
  /** Cartes qui répondent aux filtres ; `cartes` n'en donne qu'une page. */
  total: number;
  cartes: CarteDto[];
}

export type TypeDepart = 'SORTIE' | 'SUSPENSION';
export type MotifDepart = 'DIPLOME' | 'ABANDON' | 'TRANSFERT' | 'EXCLUSION' | 'DECES';

export const LIBELLES_MOTIF_DEPART: Record<MotifDepart, string> = {
  DIPLOME: 'Diplômé',
  ABANDON: 'Abandon',
  TRANSFERT: 'Transfert vers un autre établissement',
  EXCLUSION: 'Exclusion',
  DECES: 'Décès',
};

export interface DepartDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  type: TypeDepart;
  motif: MotifDepart | null;
  dateEffet: string;
  retourPrevu: string | null;
  decision: string;
  saisiPar: string | null;
  /** Null tant que l'étudiant n'est pas réintégré. */
  dateRetour: string | null;
  retourDecision: string | null;
  retourPar: string | null;
}

export interface DepartSaisieDto {
  eleveId: string;
  type: TypeDepart;
  motif: MotifDepart | null;
  dateEffet: string;
  retourPrevu: string | null;
  decision: string;
}

export interface EtudiantTrouveDto {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  situation: Situation;
  formation: string | null;
  niveau: number | null;
  annee: string | null;
  /** Premier jour possible pour un départ ; null sans inscription. */
  dateMin: string | null;
}
