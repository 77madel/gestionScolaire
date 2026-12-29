export interface MatiereDto {
  id: string;
  libelle: string;
  code: string | null;
  /** Le même texte que l'équipement d'une salle ; vide : une salle ordinaire. */
  typeSalle: string | null;
}
