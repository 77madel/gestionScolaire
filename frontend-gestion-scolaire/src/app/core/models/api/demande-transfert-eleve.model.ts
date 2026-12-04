import { StatutDemandeTransfert } from './enums';

export interface DemandeTransfertEleveDto {
  id: string;
  eleveOrigineId: string;
  etablissementOrigineId: string;
  etablissementDestinationId: string;
  nom: string;
  prenom: string;
  dateNaissance: string;
  lieuNaissance: string | null;
  sexe: 'M' | 'F';
  motif: string | null;
  statut: StatutDemandeTransfert;
  proposeParId: string;
  dateProposition: string;
  traiteeParId: string | null;
  dateTraitement: string | null;
  commentaireReponse: string | null;
}
