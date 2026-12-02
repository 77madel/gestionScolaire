export interface EnseignantDto {
  id: string;
  utilisateurId: string | null;
  matriculeEnseignant: string;
  nom: string;
  prenom: string;
  specialite: string | null;
  telephone: string | null;
  email: string | null;
  dateEmbauche: string | null;
  statut: 'ACTIF' | 'INACTIF';
  /** Charge horaire hebdomadaire maximale contractuelle ; null = pas de limite contrôlée - cf. CLS-06. */
  volumeHoraireMax: number | null;
}

/** Payload de POST /api/enseignants/creer-avec-compte : fiche enseignant + son compte de connexion. */
export interface EnseignantCreationDto {
  enseignant: Omit<EnseignantDto, 'id' | 'utilisateurId'>;
  login: string;
  motDePasse: string;
}
