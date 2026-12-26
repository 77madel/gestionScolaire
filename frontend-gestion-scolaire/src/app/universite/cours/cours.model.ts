import { DatePipe } from '@angular/common';

export interface CoursDto {
  anneeId: string;
  annee: string;
  ecId: string;
  code: string;
  intitule: string;
  formation: string;
  semestre: number;
  groupes: string[];
  enseignants: string[];
  supports: number;
  /** Séances déjà commencées, et celles d'entre elles qui sont au cahier de textes. */
  seances: number;
  remplies: number;
  devoirs: number;
  /** Devoirs que l'étudiant peut encore remettre. */
  aRemettre: number;
}

export interface GroupeCoursDto {
  id: string;
  nom: string;
}

export interface SeanceCoursDto {
  id: string;
  debut: string;
  fin: string;
  groupes: string;
  commencee: boolean;
  remplie: boolean;
}

export interface SupportDto {
  id: string;
  titre: string;
  description: string | null;
  lien: string | null;
  nomFichier: string | null;
  poids: number | null;
  publieLe: string;
  publie: boolean;
  groupeId: string | null;
  seanceId: string | null;
  cible: string;
  auteur: string | null;
  modifiable: boolean;
}

export interface CahierDto {
  id: string;
  jour: string;
  contenu: string;
  travail: string | null;
  travailPour: string | null;
  groupeId: string | null;
  seanceId: string | null;
  cible: string;
  auteur: string | null;
  modifiable: boolean;
}

export interface DepotDto {
  id: string;
  numero: string;
  etudiant: string | null;
  matricule: string | null;
  nomFichier: string;
  poids: number;
  empreinte: string;
  commentaire: string | null;
  deposeLe: string;
  enRetard: boolean;
  retour: string | null;
  retourLe: string | null;
}

export interface DevoirDto {
  id: string;
  titre: string;
  consigne: string | null;
  nomFichier: string | null;
  poids: number | null;
  publieLe: string;
  publie: boolean;
  limite: string;
  retardAccepte: boolean;
  groupeId: string | null;
  cible: string;
  auteur: string | null;
  modifiable: boolean;
  depots: number;
  attendus: number;
  mien: DepotDto | null;
  /** Pourquoi l'étudiant ne peut pas, ou plus, remettre son travail. */
  refus: string | null;
}

export interface ReglageCoursDto {
  supportMo: number;
  depotMo: number;
}

export interface EspaceCoursDto {
  cours: CoursDto;
  cloture: boolean;
  redacteur: boolean;
  groupes: GroupeCoursDto[];
  seances: SeanceCoursDto[];
  supports: SupportDto[];
  cahier: CahierDto[];
  devoirs: DevoirDto[];
  reglage: ReglageCoursDto;
}

export interface DevoirDetailDto {
  cours: CoursDto;
  devoir: DevoirDto;
  depots: DepotDto[];
  manquants: { etudiant: string; matricule: string }[];
}

/** Champs d'un formulaire avec fichier ; un champ vide n'est pas envoyé. */
export type Champs = Record<string, string | boolean | null>;

export interface CahierSaisie {
  seanceId: string | null;
  groupeId: string | null;
  jour: string | null;
  contenu: string;
  travail: string | null;
  travailPour: string | null;
}

export const FORMATS_ACCEPTES = '.pdf,.docx,.xlsx,.pptx,.jpg,.jpeg,.png';

/** « 340 Ko » ou « 2,4 Mo » : l'étudiant sait ce qu'il va télécharger (EF-CRS-06). */
export function poids(octets: number): string {
  return octets < 1_000_000 ? `${Math.max(1, Math.round(octets / 1000))} Ko` : `${(octets / 1_000_000).toFixed(1).replace('.', ',')} Mo`;
}

export function nomSeance(s: SeanceCoursDto): string {
  return `${s.groupes}, ${new DatePipe('fr-FR').transform(s.debut, "EEEE dd/MM 'à' HH:mm")}`;
}

/** Destinataire choisi dans une seule liste : « », « g:… » ou « s:… ». */
export function cibleDe(contenu: { groupeId: string | null; seanceId?: string | null }): string {
  return contenu.seanceId ? `s:${contenu.seanceId}` : contenu.groupeId ? `g:${contenu.groupeId}` : '';
}

export function depuisCible(cible: string): { groupeId: string | null; seanceId: string | null } {
  return { groupeId: cible.startsWith('g:') ? cible.slice(2) : null, seanceId: cible.startsWith('s:') ? cible.slice(2) : null };
}

/** Ce que voit l'étudiant d'un devoir, en un mot. */
export function etatDevoir(d: DevoirDto): { libelle: string; badge: string } {
  const badge = (couleur: string) => `badge-statut badge-statut--${couleur}`;
  if (d.mien?.retour) return { libelle: 'Corrigé', badge: badge('bleu') };
  if (d.mien) return d.mien.enRetard ? { libelle: 'Remis en retard', badge: badge('orange') } : { libelle: 'Remis', badge: badge('vert') };
  if (d.refus) return { libelle: 'Non remis', badge: badge('rouge') };
  return new Date(d.limite) < new Date() ? { libelle: 'En retard, encore accepté', badge: badge('orange') } : { libelle: 'À remettre', badge: badge('orange') };
}
