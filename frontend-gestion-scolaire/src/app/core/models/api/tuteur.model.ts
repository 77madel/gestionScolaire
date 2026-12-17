export interface TuteurDto {
  id: string;
  eleveId: string;
  nom: string;
  prenom: string;
  lienParente: string;
  telephone: string;
  email: string | null;
  adresse: string | null;
  tuteurPrincipal: boolean;
  /** Informations de l'élève rattaché (toujours renvoyées par le backend). */
  eleveNomComplet: string;
  eleveMatricule: string;
  /** Non nul si un compte de connexion (rôle PARENT) a été créé pour ce tuteur - jamais envoyé par le client. */
  utilisateurId: string | null;
}
