/** Examens nationaux (miroir de ExamenNational côté backend). */
export type ExamenNational = 'DEF' | 'BAC';

export type ResultatExamen = 'ADMIS' | 'AJOURNE';

export interface CandidatExamenDto {
  eleveId: string;
  matricule: string;
  nom: string;
  prenom: string;
  classe: string;
  resultat: ResultatExamen | null;
}

export const LIBELLES_EXAMEN: Record<ExamenNational, string> = {
  DEF: 'DEF (fin de 9e année)',
  BAC: 'Baccalauréat (Terminale)',
};
