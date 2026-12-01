export enum StatutSoumission {
  SOUMIS = 'SOUMIS',
  CORRIGE = 'CORRIGE',
}

/** CRUD administration/enseignant (/api/devoirs) - un enseignant ne gère que ses propres devoirs. */
export interface DevoirDto {
  id: string;
  titre: string;
  consignes: string | null;
  matiereId: string;
  classeId: string;
  enseignantId: string;
  anneeScolaireId: string;
  dateCreation: string;
  dateLimite: string | null;
  nomFichierConsigne: string | null;
  aFichierConsigne: boolean;
}

/** Vue enseignant d'une soumission (avec l'identité de l'élève) - /api/devoir-soumissions. */
export interface DevoirSoumissionDto {
  id: string;
  devoirId: string;
  eleveId: string;
  eleveNomComplet: string;
  eleveMatricule: string;
  dateSoumission: string;
  nomFichierReponse: string | null;
  statut: StatutSoumission;
  note: number | null;
  appreciation: string | null;
  nomFichierCorrige: string | null;
  aFichierCorrige: boolean;
  dateCorrection: string | null;
}

/** Espace élève "Devoirs" : un devoir fusionné avec la propre soumission de l'élève connecté. */
export interface DevoirEleveDto {
  id: string;
  titre: string;
  consignes: string | null;
  matiere: string;
  enseignantNomComplet: string;
  dateCreation: string;
  dateLimite: string | null;
  aFichierConsigne: boolean;
  soumissionId: string | null;
  dateSoumission: string | null;
  nomFichierReponse: string | null;
  statut: StatutSoumission | null;
  note: number | null;
  appreciation: string | null;
  aFichierCorrige: boolean;
}
