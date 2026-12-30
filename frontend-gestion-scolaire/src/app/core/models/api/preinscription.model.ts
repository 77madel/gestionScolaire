import { RessemblanceDto } from './eleve.model';
import { TypePieceJustificative } from './enums';

export type StatutPreinscription = 'DEPOSEE' | 'ACCEPTEE' | 'REFUSEE';

/** Ce que la famille remplit sur la page publique. */
export interface DemandePreinscriptionDto {
  nom: string;
  prenom: string;
  dateNaissance: string;
  naissanceApproximative: boolean;
  lieuNaissance: string | null;
  sexe: 'M' | 'F';
  nationalite: string | null;
  nomPere: string | null;
  nomMere: string | null;
  adresse: string | null;
  commune: string | null;
  niveauId: string;
  etablissementOrigine: string | null;
  tuteurNom: string;
  tuteurPrenom: string;
  tuteurLien: string;
  tuteurTelephone: string;
  tuteurWhatsapp: string | null;
  tuteurEmail: string | null;
  tuteurLangue: string;
  accordDonnees: boolean;
  accordPhoto: boolean;
}

export interface AccueilPreinscriptionDto {
  ecole: string;
  ouverte: boolean;
  message: string | null;
  niveaux: { id: string; libelle: string }[];
  pieces: TypePieceJustificative[];
}

export interface AccesPreinscriptionDto {
  numero: string;
  code: string;
}

export interface SuiviPreinscriptionDto {
  numero: string;
  nom: string;
  prenom: string;
  niveau: string;
  statut: StatutPreinscription;
  motif: string | null;
  deposeeLe: string;
  piecesDeposees: TypePieceJustificative[];
}

export interface PreinscriptionDto extends Omit<DemandePreinscriptionDto, 'accordDonnees'> {
  id: string;
  numero: string;
  niveau: string;
  statut: StatutPreinscription;
  motif: string | null;
  deposeeLe: string;
  inscriptionId: string | null;
  pieces: { id: string; type: TypePieceJustificative; nomFichier: string }[];
  doublons: RessemblanceDto[];
}
