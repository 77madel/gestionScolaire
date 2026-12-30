/** Ce qui attend un geste ; lien : la page où le faire. */
export interface PointDto {
  titre: string;
  detail: string;
  lien: string;
  nombre: number;
}

/** taux : absences en pourcentage des présences attendues, vide si aucun appel n'a été fait. */
export interface SemaineDto {
  lundi: string;
  absences: number;
  attendues: number;
  taux: number | null;
}

export interface AppelManquantDto {
  date: string;
  debut: string;
  classe: string;
  matiere: string;
  enseignant: string;
}

export interface NoteManquanteDto {
  enseignant: string;
  classe: string;
  matiere: string;
  manque: string;
}

export interface ClasseTableauDto {
  classeId: string;
  classe: string;
  niveau: string;
  eleves: number;
  filles: number;
  places: number | null;
  absences: number | null;
  reussite: number | null;
}

/** Ce que les droits du compte n'ouvrent pas arrive vide. */
export interface TableauDirectionDto {
  annee: string;
  eleves: number;
  filles: number;
  points: PointDto[];
  semaines: SemaineDto[];
  appelsPrevus: number;
  appelsManquants: AppelManquantDto[];
  periodeNotes: string | null;
  limiteNotes: string | null;
  notesManquantes: NoteManquanteDto[];
  reussite: { periode: string; bulletins: number; publies: number; reussite: number | null } | null;
  recouvrement: { pourcentage: number; attendu: number; reste: number } | null;
  classes: ClasseTableauDto[];
}

/** repartition : nombre d'élèves dans chaque dixième du barème. reussite : part de ceux qui ont la moyenne. */
export interface ChiffresDto {
  notes: number;
  moyenne: number | null;
  min: number | null;
  max: number | null;
  reussite: number | null;
  repartition: number[];
}

export interface MatiereResultatsDto {
  matiereId: string;
  matiere: string;
  enseignant: string;
  chiffres: ChiffresDto;
}

export interface ClasseResultatsDto {
  classeId: string;
  classe: string;
  niveau: string;
  bareme: number;
  eleves: number;
  /** D'après les bulletins ; vide pour un enseignant qui n'est pas le professeur principal. */
  generale: ChiffresDto | null;
  publies: number;
  matieres: MatiereResultatsDto[];
}

export interface ResultatsPeriodeDto {
  periodeId: string;
  periode: string;
  annee: string;
  classes: ClasseResultatsDto[];
}

export interface ExamenAnneeDto {
  examen: string;
  presentes: number;
  admis: number;
  taux: number | null;
  interne: number | null;
}

export interface AnneeResultatsDto {
  anneeId: string;
  annee: string;
  enCours: boolean;
  eleves: number;
  filles: number;
  reussite: number | null;
  passages: number;
  redoublements: number;
  tauxPassage: number | null;
  abandons: number;
  examens: ExamenAnneeDto[];
}

export interface NiveauEtatDto {
  niveau: string;
  classes: number;
  garcons: number;
  filles: number;
  nouveauxGarcons: number;
  nouvellesFilles: number;
  redoublants: number;
  redoublantes: number;
  abandonsGarcons: number;
  abandonsFilles: number;
}

export interface RepartitionEtatDto {
  libelle: string;
  garcons: number;
  filles: number;
}

export interface EtatStatistiqueDto {
  ecole: string;
  annee: string;
  au: string;
  anneeAge: number;
  niveaux: NiveauEtatDto[];
  ages: { ages: number[]; niveaux: { niveau: string; garcons: number[]; filles: number[] }[] };
  statuts: RepartitionEtatDto[];
  departs: RepartitionEtatDto[];
  personnel: { libelle: string; hommes: number; femmes: number; nonPrecise: number }[];
  diplomes: { libelle: string; nombre: number }[];
  aVerifier: string[];
}

export type DestinataireEtat = 'CAP' | 'AE' | 'AUTRE';

export const DESTINATAIRES_ETAT: Record<DestinataireEtat, string> = { CAP: "CAP (centre d'animation pédagogique)", AE: "Académie d'enseignement", AUTRE: 'Autre administration' };

export interface EtatDemandeSaisieDto {
  destinataire: DestinataireEtat;
  objet: string | null;
  anneeId: string;
  dateSituation: string;
  aRendreLe: string | null;
}

export interface EtatDemandeDto extends EtatDemandeSaisieDto {
  id: string;
  annee: string;
  remarque: string | null;
  transmisLe: string | null;
  transmisPar: string | null;
}

/** Une ligne à comparer aux autres : une classe, ou une matière d'une classe. */
export interface LigneResultats {
  cle: string;
  titre: string;
  detail: string;
  bareme: number;
  chiffres: ChiffresDto;
}

/** Les lignes du tableau des résultats : les classes, les matières d'une classe, ou une matière dans toutes les classes. */
export function lignesResultats(classes: ClasseResultatsDto[], classeId: string, matiereId: string): LigneResultats[] {
  const choisies = classes.filter((c) => !classeId || c.classeId === classeId);
  // Un enseignant n'a pas de moyenne générale à voir : ses matières prennent la place.
  if (!classeId && !matiereId && choisies.some((c) => c.generale)) {
    return choisies.filter((c) => c.generale && (c.eleves || c.generale.notes)).map((c) => ({ cle: c.classeId, titre: c.classe, detail: `${c.eleves} ${c.eleves > 1 ? 'élèves' : 'élève'} aujourd'hui`, bareme: c.bareme, chiffres: c.generale! }));
  }
  return choisies.flatMap((c) =>
    c.matieres
      .filter((m) => !matiereId || m.matiereId === matiereId)
      .map((m) => ({ cle: c.classeId + m.matiereId, titre: classeId ? m.matiere : matiereId ? c.classe : `${c.classe}, ${m.matiere}`, detail: m.enseignant || 'Sans enseignant', bareme: c.bareme, chiffres: m.chiffres }))
  );
}

/** « de 10 à 12 » : les notes du dixième numéro i. */
export function trancheDeNotes(i: number, bareme: number): string {
  return `de ${(i * bareme) / 10} à ${((i + 1) * bareme) / 10}`;
}

/** 12.5 devient « 12,50 » ; vide sans note. */
export function enNote(valeur: number | null): string {
  return valeur === null ? '' : valeur.toFixed(2).replace('.', ',');
}
