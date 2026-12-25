import { AnneeSaisieDto } from './scolarite.model';

/** Bornes proposées par les sélecteurs de date ; le serveur contrôle les mêmes règles à l'enregistrement. */
export interface Bornes {
  min: string;
  max: string;
}

export interface BornesAnnee {
  debut: Bornes;
  fin: Bornes;
}

const DUREE_MIN_JOURS = 180;
const MOIS_ADMISSION_AVANT_RENTREE = 9;
const AGE_MINIMAL = 14;
const AGE_MAXIMAL = 100;

function iso(date: Date): string {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}

export function aujourdHui(): string {
  return iso(new Date());
}

/** Un jour absent du mois d'arrivée (29 février, 31) est ramené au dernier jour de ce mois, comme le fait le serveur. */
export function decaler(jour: string, { mois = 0, jours = 0 }: { mois?: number; jours?: number }): string {
  const [a, m, j] = jour.split('-').map(Number);
  const dernier = new Date(a, m + mois, 0).getDate();
  return iso(new Date(a, m - 1 + mois, Math.min(j, dernier) + jours));
}

/** Null tant que l'année n'est pas écrite sous la forme 2026-2027. */
export function bornesAnnee(saisie: AnneeSaisieDto, ouverte = false): BornesAnnee | null {
  const annees = /^(\d{4})-(\d{4})$/.exec(saisie.libelle.trim());
  if (!annees || +annees[2] !== +annees[1] + 1) return null;
  const premier = `${annees[1]}-01-01`;
  const dernier = `${annees[2]}-12-31`;
  const debutMax = decaler(dernier, { jours: -DUREE_MIN_JOURS });
  const debut = { min: premier, max: ouverte && aujourdHui() < debutMax ? aujourdHui() : debutMax };
  if (!saisie.dateDebut) return { debut, fin: { min: decaler(premier, { jours: DUREE_MIN_JOURS }), max: dernier } };
  const douzeMois = decaler(decaler(saisie.dateDebut, { mois: 12 }), { jours: -1 });
  return { debut, fin: { min: decaler(saisie.dateDebut, { jours: DUREE_MIN_JOURS }), max: douzeMois < dernier ? douzeMois : dernier } };
}

/** Les admissions commencent avant la rentrée, mais pas d'une année à l'autre. */
export function bornesCampagne(annee: { dateDebut: string; dateFin: string }): Bornes {
  return { min: decaler(annee.dateDebut, { mois: -MOIS_ADMISSION_AVANT_RENTREE }), max: annee.dateFin };
}

export function bornesNaissance(): Bornes {
  return { min: decaler(aujourdHui(), { mois: -12 * AGE_MAXIMAL }), max: decaler(aujourdHui(), { mois: -12 * AGE_MINIMAL }) };
}
