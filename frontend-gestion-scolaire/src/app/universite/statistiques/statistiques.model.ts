export type FormatStatistique = 'TEXTE' | 'NOMBRE' | 'ECART' | 'TAUX' | 'HEURES' | 'MONTANT';
export type DomaineStatistique = 'EFFECTIFS' | 'ADMISSIONS' | 'REUSSITE' | 'FINANCES' | 'HEURES' | 'SALLES';
export type Valeur = string | number | null;

/** precedent : même chiffre l'année précédente, absent si on ne peut pas comparer. definition : ce que mesure le chiffre. */
export interface ChiffreDto {
  titre: string;
  format: FormatStatistique;
  valeur: number | null;
  precedent: number | null;
  definition: string;
}

/** graphique : rang de la colonne à montrer aussi en barres. chaleur : chaque taux se colore selon sa valeur. */
export interface TableauDto {
  titre: string;
  note: string | null;
  colonnes: { titre: string; format: FormatStatistique }[];
  lignes: { valeurs: Valeur[]; lien: string | null }[];
  total: Valeur[] | null;
  graphique: number | null;
  chaleur: boolean;
}

export interface StatistiqueDto {
  titre: string;
  entete: string | null;
  annee: string;
  anneePrecedente: string | null;
  chiffres: ChiffreDto[];
  tableaux: TableauDto[];
}

/** jours : de 1 (lundi) à 7 (dimanche). creneau : en minutes. */
export interface ReglageStatistiqueDto {
  ouverture: string;
  fermeture: string;
  creneau: number;
  jours: number[];
}

export interface AxeDto {
  code: string;
  libelle: string;
  enColonnes: boolean;
}

export interface ModeleEtatDto {
  id: string | null;
  titre: string;
  entete: string | null;
  lignes: string;
  sousLignes: string | null;
  colonnes: string;
  unite: string | null;
}

export const DOMAINES: { code: DomaineStatistique; libelle: string }[] = [
  { code: 'EFFECTIFS', libelle: 'Effectifs' },
  { code: 'ADMISSIONS', libelle: 'Admissions' },
  { code: 'REUSSITE', libelle: 'Réussite' },
  { code: 'FINANCES', libelle: 'Finances' },
  { code: 'HEURES', libelle: 'Heures' },
  { code: 'SALLES', libelle: 'Salles' },
];

/** Du plus clair au plus foncé ; le texte reste lisible sur chaque teinte. */
const TEINTES = [
  { jusqua: 0, fond: 'transparent', texte: 'inherit' },
  { jusqua: 25, fond: '#cce3fd', texte: '#1f2937' },
  { jusqua: 50, fond: '#84b9f3', texte: '#1f2937' },
  { jusqua: 75, fond: '#338ced', texte: '#0b1220' },
  { jusqua: Infinity, fond: '#1b64be', texte: '#ffffff' },
];

export function formater(valeur: Valeur, format: FormatStatistique): string {
  if (valeur === null) return '-';
  if (typeof valeur === 'string') return valeur;
  const nombre = valeur.toLocaleString('fr-FR', { maximumFractionDigits: 2 });
  switch (format) {
    case 'TAUX':
      return `${nombre} %`;
    case 'HEURES':
      return `${nombre} h`;
    case 'MONTANT':
      return `${nombre} FCFA`;
    case 'ECART':
      return valeur > 0 ? `+${nombre}` : nombre;
    default:
      return nombre;
  }
}

/** Écart avec l'année précédente ; deux taux se comparent en points. */
export function evolution(c: ChiffreDto): string {
  if (c.valeur === null || c.precedent === null) return '';
  const ecart = Math.round((c.valeur - c.precedent) * 100) / 100;
  if (!ecart) return 'comme';
  const texte = formater(Math.abs(ecart), c.format === 'TAUX' ? 'NOMBRE' : c.format);
  return `${ecart > 0 ? '+' : '-'}${texte}${c.format === 'TAUX' ? (Math.abs(ecart) < 2 ? ' point' : ' points') : ''}`;
}

export function teinte(valeur: Valeur): { fond: string; texte: string } {
  const taux = typeof valeur === 'number' ? valeur : 0;
  return TEINTES.find((t) => taux <= t.jusqua)!;
}

/** Longueur de chaque barre, en % : un taux se lit sur 100, le reste sur la plus grande valeur. */
export function longueurs(t: TableauDto): number[] {
  if (t.graphique === null) return [];
  const rang = t.graphique;
  const valeurs = t.lignes.map((l) => Math.max(0, Number(l.valeurs[rang] ?? 0)));
  const max = Math.max(...valeurs, t.colonnes[rang].format === 'TAUX' ? 100 : 0);
  return valeurs.map((v) => (max ? (v / max) * 100 : 0));
}
