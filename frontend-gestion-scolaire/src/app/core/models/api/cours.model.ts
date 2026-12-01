export enum TypeSupport {
  PDF = 'PDF',
  VIDEO = 'VIDEO',
  LIEN = 'LIEN',
  DOCUMENT = 'DOCUMENT',
  EXERCICE = 'EXERCICE',
}

/** Carte d'un cours dans la liste "Mes cours" (espace élève). */
export interface CoursListeDto {
  id: string;
  titre: string;
  description: string | null;
  matiere: string;
  matiereCode: string | null;
  enseignantNomComplet: string;
  enseignantPhoto: string | null;
  nbChapitres: number;
  nbSupports: number;
  dateCreation: string;
}

/** urlExterne n'est renseigné que pour un support de type LIEN. */
export interface SupportDto {
  id: string;
  titre: string;
  type: TypeSupport;
  nomFichierOriginal: string | null;
  urlExterne: string | null;
  ordre: number;
  dateAjout: string;
}

/** Nœud de l'arborescence d'un cours (chapitre ou sous-chapitre, récursif via sousChapitres). */
export interface ChapitreDto {
  id: string;
  titre: string;
  ordre: number;
  nbSupports: number;
  sousChapitres: ChapitreDto[];
  supports: SupportDto[];
}

/** Détail d'un cours avec l'arborescence complète des chapitres. */
export interface CoursDetailDto {
  id: string;
  titre: string;
  description: string | null;
  matiere: string;
  matiereCode: string | null;
  classeNom: string;
  enseignantNomComplet: string;
  enseignantPhoto: string | null;
  dateCreation: string;
  nbChapitres: number;
  nbSupports: number;
  chapitres: ChapitreDto[];
}

/** CRUD administration/enseignant (/api/cours) - un enseignant ne gère que ses propres cours. */
export interface CoursAdminDto {
  id: string;
  titre: string;
  description: string | null;
  matiereId: string;
  classeId: string;
  enseignantId: string;
  anneeScolaireId: string;
  dateCreation: string;
  actif: boolean;
}

/** CRUD administration/enseignant (/api/chapitres) - structure plate, pas l'arborescence. */
export interface ChapitreCrudDto {
  id: string;
  titre: string;
  ordre: number;
  coursId: string;
  chapitreParentId: string | null;
}
