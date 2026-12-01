import { TypePieceJustificative } from './enums';

export interface PieceJustificativeDto {
  id: string;
  inscriptionId: string;
  type: TypePieceJustificative;
  nomFichierOriginal: string;
  dateAjout: string;
}
