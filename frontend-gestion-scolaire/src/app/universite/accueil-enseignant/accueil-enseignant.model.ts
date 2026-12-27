import { SeanceDto } from '../planning/planning.model';

export interface CoursAccueilDto {
  anneeId: string;
  ecId: string;
  code: string;
  intitule: string;
  formation: string;
  semestre: number;
  groupes: string[];
  etudiants: number;
  minutesFaites: number;
  minutesPrevues: number;
  /** Séances commencées, et celles d'entre elles qui sont au cahier de textes. */
  seances: number;
  remplies: number;
  sansAppel: number;
  /** En % des heures appelées. */
  presence: number | null;
  moyenne: number | null;
  notesSaisies: number;
  notesAttendues: number;
  limiteNotes: string | null;
  notesEnRetard: boolean;
  aCorriger: number;
}

export interface SeanceAccueilDto {
  seance: SeanceDto;
  /** true : fait ; false : à faire maintenant ; null : ce n'est pas l'heure. */
  appel: boolean | null;
}

export interface AccueilEnseignantDto {
  enseignant: string;
  specialite: string | null;
  annee: string | null;
  groupes: number;
  etudiants: number;
  minutesSemaine: number;
  seancesAujourdhui: number;
  prochaines: SeanceAccueilDto[];
  cours: CoursAccueilDto[];
}

export interface Tache {
  texte: string;
  action: string;
  lien: string[];
  urgente: boolean;
}

/** « 12 h » ou « 1 h 30 ». */
export function heures(minutes: number): string {
  const reste = minutes % 60;
  return `${Math.floor(minutes / 60)} h${reste ? ` ${String(reste).padStart(2, '0')}` : ''}`;
}

/** Ce que l'enseignant doit faire, du plus pressé au moins pressé. */
export function taches(a: AccueilEnseignantDto): Tache[] {
  const liste: Tache[] = a.prochaines.filter((p) => p.appel === false)
    .map((p) => ({ texte: `Appel à faire maintenant : ${p.seance.ecIntitule}`, action: "Faire l'appel", lien: ['/ecole/appel', p.seance.id], urgente: true }));
  for (const c of a.cours) {
    const cours = ['/universite/cours', c.anneeId, c.ecId];
    const manquantes = c.notesAttendues - c.notesSaisies;
    const vides = c.seances - c.remplies;
    if (manquantes > 0) liste.push({ texte: `${c.intitule} : ${pluriel(manquantes, 'note')} à saisir`, action: 'Saisir', lien: ['/ecole/evaluations', c.anneeId, c.ecId], urgente: c.notesEnRetard });
    if (c.aCorriger) liste.push({ texte: `${c.intitule} : ${pluriel(c.aCorriger, 'travail', 'travaux')} à corriger`, action: 'Voir', lien: cours, urgente: false });
    if (vides > 0) liste.push({ texte: `${c.intitule} : ${pluriel(vides, 'séance')} à noter au cahier de textes`, action: 'Remplir', lien: cours, urgente: false });
  }
  return liste.sort((x, y) => Number(y.urgente) - Number(x.urgente));
}

function pluriel(nombre: number, mot: string, mots = `${mot}s`): string {
  return `${nombre} ${nombre > 1 ? mots : mot}`;
}
