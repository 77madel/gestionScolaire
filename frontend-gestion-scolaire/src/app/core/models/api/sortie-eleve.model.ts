export type MotifSortie = 'DIPLOME' | 'DEMISSION' | 'TRANSFERT' | 'EXCLUSION' | 'ORIENTE_LYCEE';

export interface SortieEleveDto {
  id: string;
  eleveId: string;
  motif: MotifSortie;
  dateSortie: string;
  documentJustificatif: string | null;
  nomFichierOriginal: string | null;
  validePar: string | null;
}
