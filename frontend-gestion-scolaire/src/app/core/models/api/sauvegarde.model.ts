/** Couple de sauvegarde (base + fichiers) partageant le même horodatage. */
export interface SauvegardeDto {
  horodatage: string;
  dateCreation: string; // ISO (LocalDateTime)
  baseDisponible: boolean;
  tailleBaseOctets: number;
  nomFichierBase: string | null;
  fichiersDisponibles: boolean;
  tailleFichiersOctets: number | null;
  nomFichierArchive: string | null;
}

export interface RestaurationResultat {
  succes: boolean;
  message: string;
  horodatageSauvegardeSecurite: string;
  redemarrageAutomatique: boolean;
}
