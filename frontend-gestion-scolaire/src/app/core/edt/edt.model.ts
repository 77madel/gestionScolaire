import { JourSemaine, TypeAbsence } from '../models/api/enums';
import { Cycle } from '../models/api/profil.model';

export type Vacation = 'JOURNEE' | 'MATIN' | 'APRES_MIDI';

export const VACATIONS: { valeur: Vacation; libelle: string }[] = [
  { valeur: 'JOURNEE', libelle: 'Toute la journée' },
  { valeur: 'MATIN', libelle: 'Le matin seulement' },
  { valeur: 'APRES_MIDI', libelle: "L'après-midi seulement" },
];

export const JOURS: JourSemaine[] = [JourSemaine.LUNDI, JourSemaine.MARDI, JourSemaine.MERCREDI, JourSemaine.JEUDI, JourSemaine.VENDREDI, JourSemaine.SAMEDI];

export interface PlageDto {
  jour: JourSemaine;
  /** HH:mm ou HH:mm:ss. */
  debut: string;
  fin: string;
}

export interface GrilleDto {
  id: string | null;
  cycle: Cycle | null;
  vacation: Vacation;
  dureeMinutes: number;
  plages: PlageDto[];
}

export interface DisponibiliteDto extends PlageDto {
  disponible: boolean;
}

export interface VersionEdtDto {
  id: string;
  version: number;
  statut: 'PROJET' | 'PUBLIE' | 'REMPLACE';
  dateEffet: string | null;
  finEffet: string | null;
  enVigueur: boolean;
  publieLe: string | null;
  publiePar: string | null;
  cours: number;
}

export interface CoursDto extends PlageDto {
  id: string;
  classeId: string;
  classe: string;
  matiereId: string;
  matiere: string;
  enseignantId: string;
  enseignant: string;
  salleId: string;
  salle: string;
  codeRegroupement: string | null;
}

export interface CoursSaisieDto extends PlageDto {
  classeId: string;
  matiereId: string;
  enseignantId: string;
  salleId: string;
}

export interface ManqueDto {
  classeIds: string[];
  classe: string;
  matiereId: string;
  matiere: string;
  enseignantId: string | null;
  enseignant: string | null;
  prevus: number;
  places: number;
}

export interface ControleDto {
  problemes: { grave: boolean; sujet: string; probleme: string; solution: string }[];
  manques: ManqueDto[];
}

export interface ResultatGenerationDto {
  demandes: number;
  places: number;
  controle: ControleDto;
}

export interface CoursTouchesDto {
  creneauId: string;
  date: string;
  classe: string;
  matiere: string;
  debut: string;
  fin: string;
  salle: string;
  remplacantId: string | null;
  candidats: { enseignantId: string; enseignant: string; competent: boolean; connaitLaClasse: boolean; coursCeJour: number }[];
}

export interface AbsenceEnseignantSaisieDto {
  enseignantId: string;
  debut: string;
  fin: string;
  motif: string | null;
  cours: { creneauId: string; date: string; remplacantId: string | null }[];
}

export interface DeplacementDto {
  creneauId: string;
  date: string;
  nouvelleDate: string;
  debut: string;
  fin: string;
  salleId: string;
  motif: string | null;
}

export interface ModificationDto {
  id: string;
  type: TypeAbsence;
  creneauId: string;
  date: string;
  classe: string;
  matiere: string;
  debut: string;
  fin: string;
  enseignant: string;
  remplacant: string | null;
  nouvelleDate: string | null;
  nouveauDebut: string | null;
  nouvelleFin: string | null;
  nouvelleSalle: string | null;
  motif: string | null;
}

export const heure = (h: string): string => h.slice(0, 5);

export const jourEnLettres = (jour: JourSemaine): string => jour[0] + jour.slice(1).toLowerCase();

/** Vide le dimanche. */
export const jourDe = (date: string): JourSemaine | undefined => JOURS[(new Date(`${date}T12:00:00`).getDay() + 6) % 7];

const enMinutes = (h: string): number => Number(h.slice(0, 2)) * 60 + Number(h.slice(3, 5));
const enHeure = (m: number): string => `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;

export const chevauche = (a: PlageDto, b: PlageDto): boolean => a.jour === b.jour && heure(a.debut) < heure(b.fin) && heure(b.debut) < heure(a.fin);

/** Coupe les plages en cours de la même durée ; un reste trop court est laissé. */
export function decouperPlages(plages: PlageDto[], minutes: number): PlageDto[] {
  return plages.flatMap((p) => {
    const cours: PlageDto[] = [];
    for (let m = enMinutes(p.debut); minutes > 0 && m + minutes <= enMinutes(p.fin); m += minutes) cours.push({ jour: p.jour, debut: enHeure(m), fin: enHeure(m + minutes) });
    return cours;
  });
}

/** Heures de cours d'une classe, comme le serveur les choisit : les horaires du cycle d'abord, puis ceux de l'école. */
export function seancesDe(grilles: GrilleDto[], cycle: Cycle | undefined, vacation: Vacation): PlageDto[] {
  const trouver = (v: Vacation): GrilleDto | undefined => grilles.find((g) => g.vacation === v && g.cycle === cycle) ?? grilles.find((g) => g.vacation === v && !g.cycle);
  const propre = trouver(vacation);
  if (propre) return decouperPlages(propre.plages, propre.dureeMinutes);
  const journee = trouver('JOURNEE');
  return journee ? decouperPlages(journee.plages, journee.dureeMinutes).filter((p) => (vacation === 'MATIN') === p.debut < '13:00') : [];
}

/** Ce qu'on est en train de placer. coursId : un cours déjà posé qu'on déplace. */
export interface EnMain {
  classeIds: string[];
  matiereId: string;
  matiere: string;
  enseignantId: string;
  enseignant: string;
  coursId?: string;
}

/** Pourquoi ce cours ne peut pas aller à cette heure ; vide s'il le peut. */
export function empechement(e: EnMain, plage: PlageDto, cours: CoursDto[], disponibilites: DisponibiliteDto[]): string {
  const deplace = cours.find((c) => c.id === e.coursId);
  const memeCours = (c: CoursDto): boolean => !!deplace && (c.id === deplace.id || (!!c.codeRegroupement && c.codeRegroupement === deplace.codeRegroupement && c.jour === deplace.jour && c.debut === deplace.debut));
  const genants = cours.filter((c) => !memeCours(c) && chevauche(c, plage));
  const classe = genants.find((c) => e.classeIds.includes(c.classeId));
  if (classe) return `${classe.classe} a déjà ${classe.matiere}`;
  const prof = genants.find((c) => c.enseignantId === e.enseignantId);
  if (prof) return `${prof.enseignant} est en ${prof.classe}`;
  const absent = disponibilites.some((d) => !d.disponible && chevauche(d, plage));
  const presences = disponibilites.filter((d) => d.disponible);
  const contient = (d: PlageDto): boolean => d.jour === plage.jour && heure(d.debut) <= heure(plage.debut) && heure(d.fin) >= heure(plage.fin);
  return absent || (presences.length && !presences.some(contient)) ? `${e.enseignant} n'est pas disponible` : '';
}
