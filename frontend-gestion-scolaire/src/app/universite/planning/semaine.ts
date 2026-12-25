import { aujourdHui, decaler } from '../bornes-dates';
import { Blocage, IndisponibiliteDto, SeanceDto, heure } from './planning.model';

/** 1 = lundi ... 7 = dimanche. */
export function jourSemaine(jour: string): number {
  const [a, m, j] = jour.split('-').map(Number);
  return new Date(a, m - 1, j).getDay() || 7;
}

export function lundiDe(jour: string): string {
  return decaler(jour, { jours: 1 - jourSemaine(jour) });
}

/** La semaine en cours, ou la plus proche qui est dans la période. */
export function semaineInitiale(periode: { debut: string; fin: string } | null): string {
  const jour = aujourdHui();
  if (!periode) return lundiDe(jour);
  return lundiDe(jour < periode.debut ? periode.debut : jour > periode.fin ? periode.fin : jour);
}

/** Même jour chaque semaine, du premier jour jusqu'à la fin comprise. */
export function datesRepetees(premiere: string, jusquAu: string): string[] {
  const dates = [premiere];
  for (let d = decaler(premiere, { jours: 7 }); jusquAu && d <= jusquAu && dates.length < 60; d = decaler(d, { jours: 7 })) dates.push(d);
  return dates;
}

export function minutes(horaire: string): number {
  const [h, m] = horaire.split(':').map(Number);
  return h * 60 + m;
}

export interface SeancePlacee {
  seance: SeanceDto;
  debut: number;
  fin: number;
  /** Rang parmi les séances simultanées, et leur nombre : elles se partagent la largeur du jour. */
  colonne: number;
  colonnes: number;
}

/** Range les séances d'un même jour côte à côte quand elles se chevauchent. */
export function placer(seances: SeanceDto[]): SeancePlacee[] {
  const placees = seances
    .map((seance) => ({ seance, debut: minutes(heure(seance.debut)), fin: minutes(heure(seance.fin)), colonne: 0, colonnes: 1 }))
    .sort((a, b) => a.debut - b.debut || b.fin - a.fin);
  let paquet: SeancePlacee[] = [];
  let finPaquet = 0;
  const clore = () => {
    const colonnes = Math.max(0, ...paquet.map((p) => p.colonne)) + 1;
    paquet.forEach((p) => (p.colonnes = colonnes));
    paquet = [];
  };
  for (const p of placees) {
    if (p.debut >= finPaquet) clore();
    const prises = paquet.filter((autre) => autre.fin > p.debut).map((autre) => autre.colonne);
    while (prises.includes(p.colonne)) p.colonne++;
    paquet.push(p);
    finPaquet = Math.max(finPaquet, p.fin);
  }
  clore();
  return placees;
}

/** Indisponibilités d'un enseignant pendant une semaine. */
export function blocages(indisponibilites: IndisponibiliteDto[], lundi: string): Blocage[] {
  const jours = Array.from({ length: 7 }, (_, i) => decaler(lundi, { jours: i }));
  return indisponibilites.flatMap((i) =>
    jours
      .filter((date) => date >= i.debut && date <= i.fin && (i.jour === null || i.jour === jourSemaine(date)))
      .map((date) => ({ date, heureDebut: i.heureDebut, heureFin: i.heureFin, libelle: i.motif ?? 'Indisponible' }))
  );
}
