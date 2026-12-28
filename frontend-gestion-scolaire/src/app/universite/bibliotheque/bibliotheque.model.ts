import { Diffusion } from '../stages/stages.model';

export type GenreOuvrage = 'LIVRE' | 'REVUE' | 'MEMOIRE' | 'NUMERIQUE';
export type EtatExemplaire = 'EN_SERVICE' | 'PERDU' | 'RETIRE';
export type ProfilLecteur = 'ETUDIANT' | 'ENSEIGNANT';

export const GENRES_OUVRAGE: Record<GenreOuvrage, string> = { LIVRE: 'Livre', REVUE: 'Revue', MEMOIRE: 'Mémoire', NUMERIQUE: 'Ressource numérique' };

export const ACCES: Record<Diffusion, string> = {
  LIBRE: 'Libre : tout le monde peut le télécharger', SUR_PLACE: 'Lecture à la bibliothèque seulement', CONFIDENTIEL: 'Confidentiel : personne ne le télécharge',
};

export interface OuvrageDto {
  id: string;
  genre: GenreOuvrage;
  titre: string;
  auteurs: string;
  sujets: string | null;
  cote: string;
  editeur: string | null;
  annee: number | null;
  isbn: string | null;
  resume: string | null;
  surPlace: boolean;
  lien: string | null;
  nomFichier: string | null;
  telechargeable: boolean;
  diffusion: Diffusion;
  soutenu: boolean;
  archive: boolean;
  exemplaires: number;
  disponibles: number;
  prochainRetour: string | null;
  enAttente: number;
}

export interface CatalogueDto {
  total: number;
  parPage: number;
  ouvrages: OuvrageDto[];
}

export interface OuvrageSaisie {
  genre: GenreOuvrage;
  titre: string;
  auteurs: string;
  sujets: string | null;
  cote: string;
  editeur: string | null;
  annee: number | null;
  isbn: string | null;
  resume: string | null;
  surPlace: boolean;
  lien: string | null;
  diffusion: Diffusion;
}

export interface LecteurCourtDto {
  profil: ProfilLecteur;
  id: string;
  nom: string;
  matricule: string;
  compte: boolean;
}

export interface PretDto {
  id: string;
  ouvrageId: string;
  titre: string;
  cote: string;
  code: string;
  lecteur: LecteurCourtDto | null;
  sortiLe: string;
  echeance: string;
  prolongations: number;
  joursDeRetard: number;
  rappeleLe: string | null;
  perduLe: string | null;
  renduLe: string | null;
  observation: string | null;
  refusProlongation: string | null;
}

export interface ReservationDto {
  id: string;
  ouvrageId: string;
  titre: string;
  cote: string;
  lecteur: LecteurCourtDto | null;
  demandeeLe: string;
  statut: 'EN_ATTENTE' | 'PRETE';
  rang: number | null;
  code: string | null;
  jusquAu: string | null;
}

export interface ExemplaireDto {
  id: string;
  code: string;
  etat: EtatExemplaire;
  pret: PretDto | null;
  miseDeCote: ReservationDto | null;
}

export interface OuvrageDetailDto {
  ouvrage: OuvrageDto;
  exemplaires: ExemplaireDto[];
  reservations: ReservationDto[];
}

export interface MemoireACataloguerDto {
  id: string;
  theme: string;
  auteur: string;
  annee: number | null;
  diffusion: Diffusion;
  transmisLe: string;
}

export interface LecteurDto {
  lecteur: LecteurCourtDto;
  detail: string;
  empechement: string | null;
  quota: number;
  prets: PretDto[];
  rendus: PretDto[];
  reservations: ReservationDto[];
  quitus: { service: string | null; donneLe: string | null } | null;
}

export interface SuiviBibliothequeDto {
  prets: PretDto[];
  reservations: ReservationDto[];
}

export interface RetourDto {
  pret: PretDto;
  misDeCotePour: ReservationDto | null;
}

export interface ReglageBibliothequeDto {
  quotaEtudiant: number;
  dureeEtudiant: number;
  prolongationsEtudiant: number;
  quotaEnseignant: number;
  dureeEnseignant: number;
  prolongationsEnseignant: number;
  reservations: number;
  miseDeCoteJours: number;
  rappelAvantJours: number;
  relanceJours: number;
  retardBloque: boolean;
}

export interface Badge {
  libelle: string;
  badge: string;
}

function badge(libelle: string, couleur: string): Badge {
  return { libelle, badge: `badge-statut badge-statut--${couleur}` };
}

function jour(date: string): string {
  return date.slice(0, 10).split('-').reverse().join('/');
}

/** Ce qu'un lecteur peut faire de cet ouvrage maintenant. */
export function disponibilite(o: OuvrageDto): Badge {
  if (!o.exemplaires) return o.telechargeable || o.lien ? badge('En ligne', 'bleu') : badge(o.genre === 'NUMERIQUE' || o.soutenu ? 'À la bibliothèque' : 'Aucun exemplaire', 'gris');
  if (!o.disponibles) return badge(o.prochainRetour ? `Sorti, retour prévu le ${jour(o.prochainRetour)}` : 'Sorti', 'orange');
  if (o.surPlace || o.diffusion !== 'LIBRE') return badge('Sur place', 'bleu');
  return badge(o.disponibles > 1 ? `${o.disponibles} disponibles` : 'Disponible', 'vert');
}

/** Un ouvrage se réserve quand tous ses exemplaires sont sortis. */
export function reservable(o: OuvrageDto): boolean {
  return o.exemplaires > 0 && !o.disponibles && !o.surPlace && o.diffusion === 'LIBRE' && !o.archive;
}

export function etatPret(p: PretDto): Badge {
  if (p.perduLe) return badge('Perdu', 'rouge');
  if (p.joursDeRetard) return badge(`${p.joursDeRetard} jour${p.joursDeRetard > 1 ? 's' : ''} de retard`, 'rouge');
  return badge(`À rendre le ${jour(p.echeance)}`, 'gris');
}

export function etatExemplaire(e: ExemplaireDto): Badge {
  if (e.etat !== 'EN_SERVICE') return badge(e.etat === 'PERDU' ? 'Perdu' : 'Retiré', e.etat === 'PERDU' ? 'rouge' : 'gris');
  if (e.pret) return badge('Prêté', 'orange');
  return e.miseDeCote ? badge('Mis de côté', 'bleu') : badge('Disponible', 'vert');
}

export function etatReservation(r: ReservationDto): Badge {
  return r.statut === 'PRETE' ? badge(`À prendre avant le ${jour(r.jusquAu!)} inclus`, 'vert') : badge(`${r.rang}${r.rang === 1 ? 'er' : 'e'} dans l'attente`, 'gris');
}

export function saisieDe(o: OuvrageDto | null): OuvrageSaisie {
  return {
    genre: o?.genre ?? 'LIVRE', titre: o?.titre ?? '', auteurs: o?.auteurs ?? '', sujets: o?.sujets ?? null, cote: o?.cote ?? '', editeur: o?.editeur ?? null, annee: o?.annee ?? null,
    isbn: o?.isbn ?? null, resume: o?.resume ?? null, surPlace: o?.surPlace ?? false, lien: o?.lien ?? null, diffusion: o?.diffusion ?? 'LIBRE',
  };
}
