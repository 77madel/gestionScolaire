/** Miroir de com.gestionscolaire.universite.web.ScolariteDto (backend). Dates au format AAAA-MM-JJ, montants en FCFA. */
export type EtatAnnee = 'PREPARATION' | 'OUVERTE' | 'CLOTUREE';
export type TypePeriode = 'COURS' | 'SESSION_NORMALE' | 'RATTRAPAGE';
export type TypeGroupe = 'CM' | 'TD' | 'TP';
export type StatutCandidature = 'BROUILLON' | 'SOUMISE' | 'ADMISE' | 'LISTE_ATTENTE' | 'REFUSEE';
export type EtatPiece = 'DEPOSEE' | 'CONFORME' | 'REJETEE';
export type LienGarant = 'PERE' | 'MERE' | 'TUTEUR_LEGAL' | 'CONJOINT' | 'AUTRE';
export type TypeInscription = 'ADMISSION' | 'PASSAGE' | 'REDOUBLEMENT' | 'EQUIVALENCE' | 'REPRISE';
export type StatutInscription = 'EN_ATTENTE' | 'VALIDEE' | 'ANNULEE';
export type ModeVersement = 'ESPECES' | 'MOBILE_MONEY' | 'VIREMENT' | 'CHEQUE';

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
  montant: number;
  verse: number;
}

export interface VersementSaisieDto {
  montant: number;
  mode: ModeVersement;
  reference: string | null;
}

export interface VersementDto extends VersementSaisieDto {
  id: string;
  numero: string;
  date: string;
  recuPar: string | null;
  motifAnnulation: string | null;
}

export interface UeSuivieDto {
  ueId: string;
  code: string;
  intitule: string;
  credits: number;
  obligatoire: boolean;
  groupeOption: string | null;
  suivie: boolean;
}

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
  versements: VersementDto[];
  semestres: SemestreSuiviDto[];
  groupes: GroupeDto[];
}

type Etiquette = { libelle: string; badge: string };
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

export const LIBELLES_MODE_VERSEMENT: Record<ModeVersement, string> = {
  ESPECES: 'Espèces',
  MOBILE_MONEY: 'Mobile money',
  VIREMENT: 'Virement',
  CHEQUE: 'Chèque',
};

/** Années d'études d'une formation : 1, 2, 3... (deux semestres par année). */
export function niveauxDe(nombreSemestres: number): number[] {
  return Array.from({ length: Math.ceil(nombreSemestres / 2) }, (_, i) => i + 1);
}
