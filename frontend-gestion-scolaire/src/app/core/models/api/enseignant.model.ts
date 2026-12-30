import { TypePersonnel } from '../../personnel/personnel-ecole.model';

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
  diplome: string | null;
  typePersonnel: TypePersonnel;
  sexe: 'M' | 'F' | null;
}

/**
 * Payload de POST /api/enseignants/creer-avec-compte : fiche enseignant + son compte de connexion.
 * L'identifiant de connexion est généré automatiquement par le serveur à partir du nom/prénom
 * (jamais saisi manuellement) - de même que le mot de passe, envoyé par e-mail.
 */
export interface EnseignantCreationDto {
  enseignant: Omit<EnseignantDto, 'id' | 'utilisateurId'>;
}
