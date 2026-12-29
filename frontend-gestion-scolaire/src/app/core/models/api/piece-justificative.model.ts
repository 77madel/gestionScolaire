import { TypePieceJustificative } from './enums';

export const PIECES: Record<TypePieceJustificative, string> = {
  EXTRAIT_NAISSANCE: 'Extrait de naissance',
  JUGEMENT_SUPPLETIF: 'Jugement supplétif',
  BULLETIN_ANTERIEUR: "Bulletins de l'année précédente",
  CERTIFICAT_SCOLARITE: 'Certificat de scolarité',
  CERTIFICAT_TRANSFERT: 'Certificat de transfert',
  ATTESTATION_DEF: 'Attestation du DEF',
  AUTRE: 'Autre document',
};

export type StatutPiece = 'RECUE' | 'ACCEPTEE' | 'REFUSEE';

export const STATUTS_PIECE: Record<StatutPiece, { libelle: string; badge: string }> = {
  RECUE: { libelle: 'À contrôler', badge: 'badge-statut badge-statut--orange' },
  ACCEPTEE: { libelle: 'Acceptée', badge: 'badge-statut badge-statut--vert' },
  REFUSEE: { libelle: 'Refusée', badge: 'badge-statut badge-statut--rouge' },
};

export interface PieceJustificativeDto {
  id: string;
  inscriptionId: string;
  type: TypePieceJustificative;
  nomFichierOriginal: string;
  dateAjout: string;
  statut: StatutPiece;
  motifRefus: string | null;
}
