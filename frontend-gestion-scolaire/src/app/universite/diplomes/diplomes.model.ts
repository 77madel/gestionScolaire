/** Miroir de com.gestionscolaire.universite.web.DiplomeDtos (backend). */
export type TypeDocument = 'ATTESTATION' | 'DIPLOME' | 'SUPPLEMENT';
export type EtatDocument = 'VALIDE' | 'REMPLACE' | 'ANNULE';

export interface MentionDto {
  nom: string;
  /** Moyenne à partir de laquelle la mention est donnée. */
  seuil: number | null;
}

export interface ReglageDiplomeDto {
  soldeExige: boolean;
  quitus: string[];
  moyenneSur: 'FORMATION' | 'DERNIERE_ANNEE';
  mentions: MentionDto[];
}

/** Dessin importé par l'université. Tailles en millimètres. */
export interface FondDto {
  id: string;
  nom: string;
  largeur: number;
  hauteur: number;
}

/** Un texte placé sur la feuille, ou le QR code. Places en millimètres depuis le coin haut gauche, taille en points. */
export interface ZoneDto {
  qr: boolean;
  /** Rang du signataire dont la signature se place ici ; 0 pour un texte ou le QR code. */
  signature: 0 | 1 | 2;
  texte: string;
  x: number;
  y: number;
  largeur: number;
  taille: number;
  police: 'TIMES' | 'HELVETICA' | 'COURIER';
  gras: boolean;
  italique: boolean;
  couleur: string;
  alignement: 'GAUCHE' | 'CENTRE' | 'DROITE';
  /** Réduire le texte au lieu d'aller à la ligne. */
  uneLigne: boolean;
}

export interface MaquetteDto {
  fondId: string;
  /** Faux si les feuilles sont déjà imprimées. */
  imprimerFond: boolean;
  zones: ZoneDto[];
  fond: FondDto | null;
}

export interface ModeleDto {
  type: TypeDocument;
  entete: string | null;
  titre: string;
  corps: string;
  signataire: string;
  fonction: string;
  secondSignataire: string | null;
  secondeFonction: string | null;
  paysage: boolean;
  /** Absente : DoniSo met le document en page. */
  maquette: MaquetteDto | null;
  /** Signatures importées ; absentes si le document se signe à la main. */
  signatureId: string | null;
  secondeSignatureId: string | null;
  validePar: string | null;
  /** Absent : texte proposé par DoniSo, pas encore validé. */
  valideLe: string | null;
}

export interface ParametresDto {
  reglage: ReglageDiplomeDto;
  modeles: ModeleDto[];
  mots: string[];
  /** S'ajoutent aux mots sur une maquette importée. */
  motsMaquette: string[];
}

export interface SemestreDiplomeDto {
  semestre: number;
  credits: number;
  requis: number;
  moyenne: number | null;
  source: string | null;
  reconnuId: string | null;
  reconnaissable: boolean;
  /** Absent : le semestre est acquis. */
  blocage: string | null;
}

export interface CandidatDto {
  inscriptionId: string;
  matricule: string;
  nom: string;
  prenom: string;
  credits: number;
  requis: number;
  moyenne: number | null;
  mention: string | null;
  semestres: SemestreDiplomeDto[];
  quitus: { service: string; donneLe: string | null; par: string | null }[];
  bloquants: string[];
  documents: { id: string; type: TypeDocument; numero: string }[];
}

export interface CandidatsDto {
  candidats: CandidatDto[];
  /** Types dont la direction a validé le modèle. */
  modeles: TypeDocument[];
  competences: string | null;
}

export interface ReconnaissanceDto {
  inscriptionIds: string[];
  semestres: number[];
  reference: string;
  moyenne: number | null;
}

export interface DocumentDto {
  id: string;
  type: TypeDocument;
  numero: string;
  etat: EtatDocument;
  matricule: string;
  nom: string;
  prenom: string;
  diplome: string;
  formation: string;
  annee: string;
  mention: string | null;
  signataires: string[];
  emisLe: string;
  emisPar: string | null;
  /** Numéro du document dont celui-ci est le duplicata. */
  remplace: string | null;
  remisLe: string | null;
  remisA: string | null;
  remisPar: string | null;
  motif: string | null;
  annuleLe: string | null;
  annulePar: string | null;
}

export interface RegistreDto {
  annees: number[];
  documents: DocumentDto[];
}

export interface MonDocumentDto {
  type: TypeDocument;
  numero: string;
  diplome: string;
  annee: string;
  emisLe: string;
  remisLe: string | null;
}

export interface DocumentPublicDto {
  type: TypeDocument;
  etat: EtatDocument;
  universite: string;
  numero: string;
  nom: string;
  prenom: string;
  diplome: string;
  formation: string;
  annee: string;
  emisLe: string;
}

export const TYPES_DOCUMENT: Record<TypeDocument, string> = {
  ATTESTATION: 'Attestation de réussite',
  DIPLOME: 'Diplôme',
  SUPPLEMENT: 'Supplément au diplôme',
};

export const ETATS_DOCUMENT: Record<EtatDocument, { libelle: string; badge: string }> = {
  VALIDE: { libelle: 'Valable', badge: 'badge-statut badge-statut--vert' },
  REMPLACE: { libelle: 'Remplacé', badge: 'badge-statut badge-statut--gris' },
  ANNULE: { libelle: 'Annulé', badge: 'badge-statut badge-statut--rouge' },
};

export type Vue = 'tous' | 'prets' | 'bloques';

export function filtrerCandidats(candidats: CandidatDto[], vue: Vue, recherche: string): CandidatDto[] {
  const mot = recherche.trim().toLowerCase();
  return candidats.filter((c) => (vue === 'tous' || (vue === 'prets') === !c.bloquants.length) && `${c.nom} ${c.prenom} ${c.nom} ${c.matricule}`.toLowerCase().includes(mot));
}

/** Étudiants cochés à qui ce document peut être imprimé : dossier complet, ou document déjà édité. */
export function editables(candidats: CandidatDto[], type: TypeDocument): CandidatDto[] {
  return candidats.filter((c) => c.documents.some((d) => d.type === type) || (!c.bloquants.length && (type !== 'SUPPLEMENT' || c.documents.some((d) => d.type === 'DIPLOME'))));
}
