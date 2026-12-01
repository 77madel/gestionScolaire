export interface ProfilUpdateDto {
  nom: string;
  prenom: string;
  email: string | null;
  telephone: string | null;
}

export interface ChangerMonMotDePasseDto {
  ancienMotDePasse: string;
  nouveauMotDePasse: string;
}
