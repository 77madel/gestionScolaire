import { StatutBulletin } from './enums';

export interface BulletinDto {
  id: string;
  eleveId: string;
  classeId: string;
  periodeId: string;
  moyenneGenerale: number | null;
  rang: number | null;
  tauxAssiduite: number | null;
  noteConduite: number | null;
  appreciationGenerale: string | null;
  decisionConseil: string | null;
  decisionConseilFinale: string | null;
  statut: StatutBulletin;
  version: number;
  dateGeneration: string;
  fichierPdf: string | null;
}

export interface BulletinMatiereDto {
  id: string;
  bulletinId: string;
  matiereId: string;
  moyenneMatiere: number | null;
  coefficient: number | null;
  appreciationMatiere: string | null;
  notesDetail: string | null;
}

/** Résultat de la génération en lot des bulletins d'une classe, dans le cadre d'un niveau entier - cf. NOT-08. */
export interface BulletinGenerationNiveauResultatDto {
  classeId: string;
  classeNom: string;
  nombreGeneres: number;
  erreur: string | null;
}
