export interface NoteDto {
  id: string;
  evaluationId: string;
  eleveId: string;
  valeur: number;
  saisiParId: string | null;
  dateSaisie: string;
}
