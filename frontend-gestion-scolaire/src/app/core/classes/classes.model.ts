export interface EffectifDto {
  classeId: string;
  effectif: number;
  filles: number;
  maximum: number;
  /** Dossiers pas encore admis ; quand la classe est pleine, sa liste d'attente. */
  enAttente: number;
  etat: 'LIBRE' | 'PRESQUE' | 'COMPLETE';
}

export const ETATS_EFFECTIF: Record<EffectifDto['etat'], { libelle: string; badge: string }> = {
  LIBRE: { libelle: 'Des places', badge: 'badge-statut badge-statut--vert' },
  PRESQUE: { libelle: 'Presque pleine', badge: 'badge-statut badge-statut--orange' },
  COMPLETE: { libelle: 'Pleine', badge: 'badge-statut badge-statut--rouge' },
};

export interface ChangementClasseDto {
  id: string;
  ancienne: string;
  nouvelle: string;
  dateEffet: string;
  motif: string;
  decidePar: string;
  enregistreLe: string;
}

export type Etendue = 'MINIMUM' | 'COMPLETE';
export type Fratries = 'ENSEMBLE' | 'SEPAREES' | 'INDIFFERENT';

export interface RepartitionEleveDto {
  inscriptionId: string;
  eleveId: string;
  nom: string;
  prenom: string;
  matricule: string;
  fille: boolean;
  redoublant: boolean;
  moyenne: number | null;
  /** Même numéro pour les frères et sœurs ; 0 pour un élève seul. */
  fratrie: number;
  classeActuelle: string;
  classeProposee: string;
}

export interface RepartitionDto {
  classes: { classeId: string; nom: string; maximum: number }[];
  eleves: RepartitionEleveDto[];
  changements: number;
}

export interface StructureDto {
  classes: number;
  affectations: number;
  tarifs: number;
  disponibilites: number;
}

export interface CopieDto {
  sourceId: string;
  affectations: boolean;
  tarifs: boolean;
  disponibilites: boolean;
}

/** Ce qui se compare d'une classe à l'autre dans une répartition. */
export function bilan(eleves: RepartitionEleveDto[]): { total: number; filles: number; redoublants: number; moyenne: number | null } {
  const notes = eleves.flatMap((e) => (e.moyenne === null ? [] : [e.moyenne]));
  return {
    total: eleves.length,
    filles: eleves.filter((e) => e.fille).length,
    redoublants: eleves.filter((e) => e.redoublant).length,
    moyenne: notes.length ? Math.round((notes.reduce((s, n) => s + n, 0) / notes.length) * 100) / 100 : null,
  };
}
