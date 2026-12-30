/** Protection des données dans une école. */
export type TypeDemandeDonnees = 'ACCES' | 'CORRECTION' | 'OPPOSITION' | 'EFFACEMENT';
export type StatutDemandeDonnees = 'RECUE' | 'ACCEPTEE' | 'REFUSEE';
export type TypeDonneeConservee = 'PREINSCRIPTIONS' | 'JUSTIFICATIFS' | 'MESSAGES' | 'ANCIENS_ELEVES' | 'POINTAGES';

/** precision : ce que la famille doit écrire ; vide si rien n'est à préciser. */
export const TYPES_DEMANDE_DONNEES: Record<TypeDemandeDonnees, { libelle: string; precision: string }> = {
  ACCES: { libelle: 'Voir les données', precision: '' },
  CORRECTION: { libelle: 'Corriger une donnée', precision: 'Ex. La date de naissance est le 5 janvier 2013' },
  OPPOSITION: { libelle: 'Refuser une utilisation', precision: "Ex. Je ne veux pas de sa photo sur le site de l'école" },
  EFFACEMENT: { libelle: 'Effacer des données', precision: 'Ex. Effacer les informations de santé' },
};
export const STATUTS_DEMANDE_DONNEES: Record<StatutDemandeDonnees, { libelle: string; couleur: string }> = {
  RECUE: { libelle: 'En attente', couleur: 'orange' }, ACCEPTEE: { libelle: 'Acceptée', couleur: 'vert' }, REFUSEE: { libelle: 'Refusée', couleur: 'rouge' },
};

/** famille : la même chose, dite aux familles. */
export const DONNEES_CONSERVEES: Record<TypeDonneeConservee, { libelle: string; detail: string; famille: string }> = {
  PREINSCRIPTIONS: { libelle: 'Préinscriptions sans suite', detail: 'Demandes refusées ou jamais traitées, avec leurs pièces.', famille: 'Une demande de préinscription sans suite, avec ses pièces' },
  JUSTIFICATIFS: { libelle: "Justificatifs d'absence", detail: "Le document envoyé par la famille. L'absence et la décision restent. La durée part de la fin de l'année scolaire.", famille: "Les justificatifs d'absence, à partir de la fin de l'année scolaire" },
  MESSAGES: { libelle: 'Messages envoyés aux familles', detail: "Le texte et la preuve d'envoi.", famille: "Les messages envoyés par l'école" },
  ANCIENS_ELEVES: { libelle: 'Photo et santé des anciens élèves', detail: "À partir du départ de l'élève. Son dossier scolaire et ses bulletins restent.", famille: "La photo et les informations de santé, à partir du départ de l'élève" },
  POINTAGES: { libelle: "Heures d'entrée à l'école", detail: 'Notées avec la carte.', famille: "Les heures d'entrée notées avec la carte" },
};

export interface DemandeDonneesDto {
  id: string;
  eleveId: string;
  eleve: string;
  demandeur: string;
  papier: boolean;
  type: TypeDemandeDonnees;
  message: string | null;
  recueLe: string;
  statut: StatutDemandeDonnees;
  reponse: string | null;
  traiteeLe: string | null;
  traiteePar: string | null;
  dossier: boolean;
}
export interface DemandesDonneesDto { attente: DemandeDonneesDto[]; traitees: DemandeDonneesDto[] }
export interface IncidentDonneesDto {
  id: string | null;
  detecteLe: string;
  description: string;
  concernes: string | null;
  mesures: string | null;
  autoriteLe: string | null;
  famillesLe: string | null;
  closLe: string | null;
  enregistrePar?: string | null;
}
export interface DureeDto { type: TypeDonneeConservee; mois: number | null; moisProposes: number; aEffacer: number }
export interface InfoDonneesDto { responsable: string | null; contact: string | null; recepisse: string | null; complement: string | null }
export interface PageDonneesDto extends InfoDonneesDto { ecole: string; durees: Partial<Record<TypeDonneeConservee, number>> }

/** 24 devient « 2 ans », 6 devient « 6 mois ». */
export function duree(mois: number): string {
  return mois % 12 ? `${mois} mois` : mois === 12 ? '1 an' : `${mois / 12} ans`;
}
