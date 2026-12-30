import { MotifSortie } from '../models/api/sortie-eleve.model';

export type TypeDocumentEcole = 'CERTIFICAT_SCOLARITE' | 'CERTIFICAT_TRANSFERT' | 'ATTESTATION_FREQUENTATION' | 'RELEVE_NOTES' | 'LISTE_CLASSE';

export const DOCUMENTS_ECOLE: Record<TypeDocumentEcole, string> = {
  CERTIFICAT_SCOLARITE: 'Certificat de scolarité',
  ATTESTATION_FREQUENTATION: 'Attestation de fréquentation',
  RELEVE_NOTES: 'Relevé de notes',
  CERTIFICAT_TRANSFERT: 'Certificat de transfert',
  LISTE_CLASSE: 'Liste de classe',
};

export const MOTIFS_SORTIE: Record<MotifSortie, string> = {
  DIPLOME: 'Études terminées',
  DEMISSION: 'Départ volontaire',
  TRANSFERT: 'Transfert',
  EXCLUSION: 'Exclusion',
  ORIENTE_LYCEE: 'Orienté vers un lycée',
  NON_ADMIS: "Non admis à l'examen",
};

export interface DocumentEcoleDto {
  id: string;
  type: TypeDocumentEcole;
  libelle: string;
  numero: string;
  objet: string;
  eleveId: string | null;
  emisLe: string;
  emisPar: string | null;
  impressions: number;
  annuleLe: string | null;
  annulePar: string | null;
  annuleMotif: string | null;
}

export interface AncienEleveDto {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string;
  motif: MotifSortie;
  dateSortie: string;
  derniereClasse: string | null;
  derniereAnnee: string | null;
  documents: number;
}

export interface ModeleDocumentDto {
  type: TypeDocumentEcole;
  libelle: string;
  titre: string;
  texte: string;
  personnalise: boolean;
  variables: { nom: string; sens: string }[];
}

export interface ReglageDocumentDto {
  enTete: string | null;
  ville: string | null;
  signataire: string | null;
  fonctionSignataire: string | null;
  visibleFamilles: boolean;
}

export interface ReglagesDocumentsDto {
  reglage: ReglageDocumentDto;
  signature: boolean;
  cachet: boolean;
  modeles: ModeleDocumentDto[];
}
