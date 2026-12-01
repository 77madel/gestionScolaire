export interface IncidentDisciplineDto {
  id: string;
  eleveId: string;
  periodeId: string;
  date: string;
  motif: string;
  saisiParId: string | null;
  dateSaisie: string;
}
