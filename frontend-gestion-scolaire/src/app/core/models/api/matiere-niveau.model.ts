export interface MatiereNiveauDto {
  id: string;
  matiereId: string;
  niveauId: string;
  coefficient: number;
  volumeHoraireHebdo: number;
  /** Filière concernée ; null = s'applique à toutes les classes du niveau - cf. CLS-04. */
  filiereId: string | null;
}
