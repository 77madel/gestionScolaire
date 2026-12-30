export type TypePersonnel = 'PERMANENT' | 'VACATAIRE' | 'FONCTIONNAIRE';
export type TypeContratEcole = 'CDI' | 'CDD' | 'VACATION' | 'MISE_A_DISPOSITION';
export type StatutHeureEcole = 'A_VALIDER' | 'VALIDEE' | 'CONTESTEE' | 'ECARTEE';
export type MotifAbsencePersonnel = 'MALADIE' | 'PERMISSION' | 'MISSION' | 'AUTRE';
export type StatutAbsencePersonnel = 'DECLAREE' | 'ACCEPTEE' | 'REFUSEE';

export const TYPES_PERSONNEL: Record<TypePersonnel, string> = { PERMANENT: 'Permanent', VACATAIRE: 'Vacataire', FONCTIONNAIRE: 'Fonctionnaire' };
export const TYPES_CONTRAT_ECOLE: Record<TypeContratEcole, string> = { CDI: 'Durée indéterminée', CDD: 'Durée déterminée', VACATION: 'Vacation', MISE_A_DISPOSITION: 'Mise à disposition' };
export const STATUTS_HEURE_ECOLE: Record<StatutHeureEcole, { libelle: string; couleur: string }> = {
  A_VALIDER: { libelle: 'À valider', couleur: 'orange' }, VALIDEE: { libelle: 'Validée', couleur: 'vert' }, CONTESTEE: { libelle: 'Contestée', couleur: 'rouge' }, ECARTEE: { libelle: 'Non retenue', couleur: 'gris' },
};
export const MOTIFS_ABSENCE_PERSONNEL: Record<MotifAbsencePersonnel, string> = { MALADIE: 'Maladie', PERMISSION: 'Permission', MISSION: 'Mission ou formation', AUTRE: 'Autre' };
export const STATUTS_ABSENCE_PERSONNEL: Record<StatutAbsencePersonnel, { libelle: string; couleur: string }> = {
  DECLAREE: { libelle: 'Attend une réponse', couleur: 'orange' }, ACCEPTEE: { libelle: 'Acceptée', couleur: 'vert' }, REFUSEE: { libelle: 'Refusée', couleur: 'rouge' },
};

export interface ContratEcoleSaisiDto {
  type: TypeContratEcole;
  dateDebut: string;
  dateFin: string | null;
}

export interface ContratEcoleDto extends ContratEcoleSaisiDto {
  id: string;
  nomFichier: string | null;
}

export interface PiecePersonnelSaisieDto {
  libelle: string;
  expireLe: string | null;
}

export interface PiecePersonnelDto extends PiecePersonnelSaisieDto {
  id: string;
  nomFichier: string | null;
}

export interface DossierPersonnelDto {
  contrats: ContratEcoleDto[];
  pieces: PiecePersonnelDto[];
}

export interface EcheancePersonnelDto {
  enseignantId: string;
  enseignant: string;
  quoi: string;
  le: string;
}

export interface MoisEnseignantDto {
  enseignantId: string;
  enseignant: string;
  type: TypePersonnel;
  aValider: number;
  validees: number;
  contestees: number;
}

export interface HeureEcoleDto {
  id: string;
  date: string;
  debut: string;
  fin: string;
  duree: number;
  cours: string;
  remplacement: boolean;
  ajoutee: boolean;
  statut: StatutHeureEcole;
  motif: string | null;
}

export interface CoursSansAppelDto {
  date: string;
  debut: string;
  fin: string;
  cours: string;
}

export interface DetailHeuresDto {
  heures: HeureEcoleDto[];
  sansAppel: CoursSansAppelDto[];
}

export interface HeureEcoleSaisieDto extends CoursSansAppelDto {
  enseignantId: string;
  motif: string;
}

export interface AbsencePersonnelSaisieDto {
  enseignantId: string | null;
  dateDebut: string;
  dateFin: string;
  motif: MotifAbsencePersonnel;
  detail: string | null;
}

export interface AbsencePersonnelDto extends AbsencePersonnelSaisieDto {
  id: string;
  enseignantId: string;
  enseignant: string;
  statut: StatutAbsencePersonnel;
  reponse: string | null;
}

/** Les douze derniers mois, le plus récent d'abord : { valeur: '2027-03', libelle: 'mars 2027' }. */
export function derniersMois(aujourdHui: string): { valeur: string; libelle: string }[] {
  const [annee, mois] = aujourdHui.split('-').map(Number);
  return Array.from({ length: 12 }, (_, i) => {
    const d = new Date(annee, mois - 1 - i, 1);
    return { valeur: `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`, libelle: d.toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' }) };
  });
}

export const enHeures = (heures: number): string => `${heures.toLocaleString('fr-FR', { maximumFractionDigits: 2 })} h`;
