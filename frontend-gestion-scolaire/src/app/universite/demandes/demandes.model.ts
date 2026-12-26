export type NatureDemande = 'SIMPLE' | 'CONTESTATION' | 'CHANGEMENT_FILIERE' | 'TRANSFERT';
export type ServiceDemande = 'ENSEIGNANT' | 'PEDAGOGIE' | 'SCOLARITE' | 'DIRECTION';
export type StatutDemande = 'RECUE' | 'EN_COURS' | 'ACCEPTEE' | 'REFUSEE' | 'RETIREE';

/** id absent : nouveau type. utilise : des demandes le portent, il se ferme sans se retirer. */
export interface TypeDemandeDto {
  id: string | null;
  intitule: string;
  nature: NatureDemande;
  delaiJours: number;
  circuit: ServiceDemande[];
  piece: string | null;
  actif: boolean;
  utilise: boolean;
}

export interface ReglageDemandeDto {
  contestationJours: number;
  remonteeJours: number;
  types: TypeDemandeDto[];
}

export interface EtapeDto {
  service: ServiceDemande;
  faite: boolean;
  enCours: boolean;
  favorable: boolean | null;
  commentaire: string | null;
  par: string | null;
  le: string | null;
}

/** aTraiter : la personne connectée peut répondre. aDecider : sa réponse clôt la demande, sinon c'est un avis. */
export interface DemandeDto {
  id: string;
  numero: string;
  type: string;
  nature: NatureDemande;
  matricule: string;
  etudiant: string;
  formation: string | null;
  statut: StatutDemande;
  message: string;
  cible: string | null;
  nomFichier: string | null;
  deposeeLe: string;
  echeance: string;
  enRetard: boolean;
  remontee: boolean;
  etapes: EtapeDto[];
  reponse: string | null;
  nomReponse: string | null;
  closePar: string | null;
  closeLe: string | null;
  aTraiter: boolean;
  aDecider: boolean;
  anneeId: string | null;
  ecId: string | null;
}

export interface NoteContestableDto {
  ecId: string;
  intitule: string;
  moyenne: number | null;
  contestee: boolean;
}

export interface ResultatContestableDto {
  pvId: string;
  annee: string;
  semestre: number;
  session: number;
  limite: string;
  ouverte: boolean;
  notes: NoteContestableDto[];
}

export interface MesDemandesDto {
  types: TypeDemandeDto[];
  resultats: ResultatContestableDto[];
  formations: { id: string; intitule: string }[];
  demandes: DemandeDto[];
}

export interface DemandeSaisie {
  type: TypeDemandeDto | null;
  message: string;
  pvId: string | null;
  ecId: string | null;
  formationId: string | null;
  etablissementAccueil: string;
  fichier: File | null;
}

export const SERVICES: Record<ServiceDemande, string> = {
  ENSEIGNANT: 'Enseignant du cours',
  PEDAGOGIE: 'Responsable pédagogique',
  SCOLARITE: 'Scolarité',
  DIRECTION: 'Direction',
};

export const NATURES: Record<NatureDemande, string> = {
  SIMPLE: 'Document ou autre demande',
  CONTESTATION: "Contestation d'une note",
  CHANGEMENT_FILIERE: 'Changement de filière',
  TRANSFERT: 'Transfert',
};

export const STATUTS_DEMANDE: Record<StatutDemande, { libelle: string; badge: string }> = {
  RECUE: { libelle: 'Reçue', badge: 'badge-statut badge-statut--bleu' },
  EN_COURS: { libelle: 'En cours', badge: 'badge-statut badge-statut--orange' },
  ACCEPTEE: { libelle: 'Acceptée', badge: 'badge-statut badge-statut--vert' },
  REFUSEE: { libelle: 'Refusée', badge: 'badge-statut badge-statut--rouge' },
  RETIREE: { libelle: 'Retirée', badge: 'badge-statut badge-statut--gris' },
};

export function estOuverte(d: DemandeDto): boolean {
  return d.statut === 'RECUE' || d.statut === 'EN_COURS';
}

export function saisieVide(): DemandeSaisie {
  return { type: null, message: '', pvId: null, ecId: null, formationId: null, etablissementAccueil: '', fichier: null };
}

/** Vrai quand la demande dit tout ce que sa nature exige. */
export function estComplete(s: DemandeSaisie): boolean {
  if (!s.type || !s.message.trim() || (s.type.piece && !s.fichier)) return false;
  switch (s.type.nature) {
    case 'CONTESTATION':
      return !!s.pvId && !!s.ecId;
    case 'CHANGEMENT_FILIERE':
      return !!s.formationId;
    case 'TRANSFERT':
      return !!s.etablissementAccueil.trim();
    default:
      return true;
  }
}

/** Services qu'on peut encore ajouter au circuit : l'enseignant ne répond qu'à une contestation. */
export function servicesAjoutables(t: TypeDemandeDto): ServiceDemande[] {
  return (Object.keys(SERVICES) as ServiceDemande[]).filter((s) => !t.circuit.includes(s) && (s !== 'ENSEIGNANT' || t.nature === 'CONTESTATION'));
}

/** Ce qui empêche d'enregistrer le circuit, ou une chaîne vide. */
export function erreurCircuit(t: TypeDemandeDto): string {
  if (!t.circuit.length) return 'Ajoutez au moins un service.';
  return t.circuit[t.circuit.length - 1] === 'ENSEIGNANT' ? "L'enseignant donne un avis : ajoutez après lui le service qui décide." : '';
}
