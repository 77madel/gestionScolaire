import { StatutPaiement, TypePaiement } from './enums';

export interface PaiementScolariteDto {
  id: string;
  eleveId: string;
  anneeScolaireId: string;
  type: TypePaiement;
  montant: number;
  datePaiement: string;
  statut: StatutPaiement;
  numeroRecu: string | null;
  encaissePar: string | null;
  annulationMotif: string | null;
  annulationDemandeeLe: string | null;
  /** Un paiement annulé garde son reçu mais ne compte plus. */
  annuleLe: string | null;
}

/** Une échéance (date limite + montant attendu) et son état par rapport aux paiements reçus. */
export interface EcheanceSituationDto {
  id: string;
  libelle: string;
  dateEcheance: string;
  montant: number;
  depassee: boolean;
  /** Le cumul des paiements de scolarité couvre-t-il cette échéance et toutes celles qui la précèdent ? */
  couverte: boolean;
}

/**
 * Situation de paiement consolidée d'un élève pour une année scolaire : relie les différents
 * types de paiement à un montant dû de référence (cf. GrilleTarifaireDto) et à un échéancier
 * (cf. EcheanceScolariteDto) pour juger un éventuel retard par échéance dépassée non couverte.
 */
export interface SituationPaiementDto {
  eleveId: string;
  anneeScolaireId: string;
  montantDuInscription: number;
  montantPayeInscription: number;
  montantDuScolarite: number;
  montantPayeScolarite: number;
  montantDuTotal: number;
  montantPayeTotal: number;
  resteAPayer: number;
  pourcentagePaye: number;
  /** Ce qui aurait dû être payé à ce jour (frais d'inscription + échéances déjà passées). */
  montantAttenduADate: number;
  enRetard: boolean;
  /** Aucun tarif configuré pour le niveau/année de cet élève - montants dus à 0 par défaut. */
  grilleTarifaireAbsente: boolean;
  echeances: EcheanceSituationDto[];
}

/** Ligne allégée de la situation de paiement d'un élève - vue d'ensemble d'une classe ou alerte établissement entier. */
export interface SituationPaiementEleveDto {
  eleveId: string;
  eleveNom: string;
  elevePrenom: string;
  eleveMatricule: string;
  classeNom: string;
  montantDuTotal: number;
  montantPayeTotal: number;
  resteAPayer: number;
  enRetard: boolean;
}
