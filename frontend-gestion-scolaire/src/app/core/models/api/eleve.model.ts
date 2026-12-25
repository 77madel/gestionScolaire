import { StatutDossier, StatutScolarite } from './enums';

export interface EleveDto {
  id: string;
  matricule: string;
  nom: string;
  prenom: string;
  dateNaissance: string;
  lieuNaissance: string | null;
  sexe: 'M' | 'F';
  photo: string | null;
  adresse: string | null;
  statutScolarite: StatutScolarite;
  statutDossier: StatutDossier;
  dateInscriptionInitiale: string;
  utilisateurId: string | null;
  /** Nombre de redoublements validés sur l'ensemble de la scolarité - cf. INS-04/INS-09. */
  nombreRedoublements: number;
  /** E-mail du compte de l'élève ; à la création, s'il est renseigné, un compte est créé et ses identifiants envoyés. */
  email?: string | null;
}
