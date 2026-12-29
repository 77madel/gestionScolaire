/** Bulletins des écoles : calculés, contrôlés, publiés, puis remis aux parents. */

export type StatutBulletin = 'BROUILLON' | 'CONTROLE' | 'PUBLIE' | 'REMPLACE';
export type SuiviBulletin = 'RETENU' | 'SANS_ADRESSE' | 'EN_ATTENTE' | 'ENVOYE' | 'RECU' | 'ECHEC' | 'OUVERT' | 'CONFIRME' | 'PAPIER' | 'ESSAI';

export const STATUTS_BULLETIN: Record<StatutBulletin, { libelle: string; couleur: string }> = {
  BROUILLON: { libelle: 'À contrôler', couleur: 'gris' },
  CONTROLE: { libelle: 'Contrôlé', couleur: 'bleu' },
  PUBLIE: { libelle: 'Publié', couleur: 'vert' },
  REMPLACE: { libelle: 'Remplacé', couleur: 'orange' },
};

export const SUIVIS_BULLETIN: Record<SuiviBulletin, { libelle: string; couleur: string }> = {
  RETENU: { libelle: 'Retenu', couleur: 'orange' },
  SANS_ADRESSE: { libelle: 'Pas prévenu', couleur: 'rouge' },
  EN_ATTENTE: { libelle: 'Envoi en cours', couleur: 'gris' },
  ENVOYE: { libelle: 'Envoyé', couleur: 'bleu' },
  RECU: { libelle: 'Message reçu', couleur: 'bleu' },
  ECHEC: { libelle: 'Pas arrivé', couleur: 'rouge' },
  OUVERT: { libelle: 'Bulletin ouvert', couleur: 'vert' },
  CONFIRME: { libelle: 'Réception confirmée', couleur: 'vert' },
  PAPIER: { libelle: 'Remis sur papier', couleur: 'vert' },
  ESSAI: { libelle: 'Essai, pas envoyé', couleur: 'gris' },
};

/** retenus : seulement pour la direction. */
export interface AvancementDto {
  classeId: string;
  classe: string;
  eleves: number;
  notesAttendues: number;
  notesSaisies: number;
  brouillons: number;
  controles: number;
  publies: number;
  retenus: number | null;
}

export interface AnomalieDto { type: string; matiereId: string | null; matiere: string | null; texte: string; bloquante: boolean }

export interface BulletinResumeDto {
  id: string;
  eleveId: string;
  matricule: string;
  eleve: string;
  moyenne: number | null;
  rang: number | null;
  exAequo: boolean;
  mention: string | null;
  mentionChoisie: boolean;
  appreciation: string | null;
  conduite: number | null;
  heuresAbsence: number | null;
  retards: number | null;
  moyenneAnnuelle: number | null;
  statut: StatutBulletin;
  version: number;
  publieLe: string | null;
  matieresSansNote: number;
  /** Seulement pour la direction. */
  remise: 'NON_PUBLIE' | 'RETENU' | 'LIBERE' | null;
  montantDu: number | null;
}

export interface MatiereChoixDto { id: string; libelle: string }

export interface ClasseBulletinsDto {
  classe: string;
  periode: string;
  /** Celles dont la personne écrit les appréciations. */
  matieres: MatiereChoixDto[];
  bareme: number;
  sansBulletin: number;
  moyenneClasse: number | null;
  moyenneMax: number | null;
  moyenneMin: number | null;
  /** La personne calcule et écrit pour le conseil de classe. */
  conseil: boolean;
  anomalies: AnomalieDto[];
  bulletins: BulletinResumeDto[];
}

export interface HistoriqueBulletinDto { periodeId: string; periode: string; annee: string; classe: string; bareme: number; bulletin: BulletinResumeDto }

export interface LigneBulletinDto {
  id: string;
  matiereId: string;
  matiere: string;
  enseignant: string | null;
  noteClasse: number | null;
  noteComposition: number | null;
  moyenne: number | null;
  coefficient: number;
  total: number | null;
  rang: number | null;
  appreciation: string | null;
}

export interface AppreciationBulletinDto { ligneId: string; eleveId: string; eleve: string; moyenne: number | null; texte: string | null; modifiable: boolean }
export interface PublicationSaisieDto { classeId: string; periodeId: string; eleves: string[]; motif: string | null }
export interface PublicationFaiteDto { publies: number; retenus: number; sansResponsable: number }
export interface CalculNiveauDto { classeId: string; classe: string; calcules: number; erreur: string | null }

export interface ReglagesBulletinDto {
  zeroAbsenceNonJustifiee: boolean;
  ecartInhabituel: number;
  relancesEnseignants: boolean;
  seuilTableauHonneur: number | null;
  afficherRangMatiere: boolean;
  retenueImpayes: boolean;
  lienJours: number;
}

export interface EnvoiBulletinDto {
  bulletinId: string;
  eleve: string;
  tuteurId: string | null;
  responsable: string | null;
  telephone: string | null;
  canal: string | null;
  suivi: SuiviBulletin;
  erreur: string | null;
  le: string | null;
}

export interface RetenuDto {
  bulletinId: string;
  eleveId: string;
  eleve: string;
  classe: string;
  periode: string;
  montantDu: number | null;
  publieLe: string;
  responsable: string | null;
  telephone: string | null;
}

/** disponible faux : le bulletin attend un règlement ; seule la personne qui paie voit le montant. */
export interface BulletinFamilleDto {
  id: string;
  periode: string;
  annee: string;
  disponible: boolean;
  bareme: number;
  moyenne: number | null;
  moyenneAnnuelle: number | null;
  rang: number | null;
  mention: string | null;
  version: number;
  publieLe: string;
  montantDu: number | null;
  confirmeLe: string | null;
}

const PROPOSITIONS: [number, string, string][] = [
  [16, 'Excellent travail, continuez ainsi.', 'Excellents résultats. Continuez ainsi.'],
  [14, 'Très bon travail.', 'Très bons résultats. Continuez vos efforts.'],
  [12, 'Bon travail.', 'Bons résultats. Vous pouvez encore progresser.'],
  [10, 'Travail convenable. Des efforts réguliers vous feront progresser.', 'Résultats convenables. Travaillez plus régulièrement.'],
  [8, 'Résultats encore fragiles. Revoyez les leçons chaque jour.', 'Résultats encore fragiles. Un travail plus régulier est nécessaire.'],
  [0, 'Des difficultés. Un soutien est nécessaire dans cette matière.', 'Des difficultés dans plusieurs matières. Un soutien est nécessaire.'],
];

/** Phrase proposée selon la moyenne ; la personne la relit et la change comme elle veut (NOT-16). */
export function appreciationProposee(moyenne: number, bareme: number, generale = false): string {
  const surVingt = (moyenne * 20) / bareme;
  return (PROPOSITIONS.find(([seuil]) => surVingt >= seuil) ?? PROPOSITIONS[PROPOSITIONS.length - 1])[generale ? 2 : 1];
}
