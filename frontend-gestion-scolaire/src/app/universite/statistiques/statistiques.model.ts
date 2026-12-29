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

export const DOMAINES: { code: DomaineStatistique; libelle: string; icone: string }[] = [
  { code: 'EFFECTIFS', libelle: 'Effectifs', icone: 'users' },
  { code: 'ADMISSIONS', libelle: 'Admissions', icone: 'user-plus' },
  { code: 'REUSSITE', libelle: 'Réussite', icone: 'award' },
  { code: 'FINANCES', libelle: 'Finances', icone: 'credit-card' },
  { code: 'HEURES', libelle: 'Heures', icone: 'clock' },
  { code: 'SALLES', libelle: 'Salles', icone: 'map-pin' },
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

/** Légende de la carte des taux, de la plus claire à la plus foncée. */
export const PALIERS = ['0 %', "jusqu'à 25 %", "jusqu'à 50 %", "jusqu'à 75 %", 'plus de 75 %'].map((libelle, i) => ({ libelle, fond: TEINTES[i].fond }));

/** BARRES : une barre par ligne. PARTS : deux lignes qui font un tout. MOIS : l'évolution dans le temps. CARTE : un taux par case. */
export type FormeGraphique = 'BARRES' | 'PARTS' | 'MOIS' | 'CARTE' | null;

export interface BarreDto {
  libelle: string;
  detail: string;
  lien: string | null;
  valeur: string;
  court: string;
  longueur: number;
  precedent: string | null;
  longueurPrecedente: number;
  ecart: string;
}

/** La colonne que le serveur demande de montrer, sinon le montant qui résume la ligne. */
export function colonneGraphique(t: TableauDto): number | null {
  const dernier = t.colonnes.length - 1;
  const resume = dernier > 1 && t.colonnes[dernier].format === 'MONTANT' && ['Montant', 'Total'].includes(t.colonnes[dernier].titre);
  return t.graphique ?? (resume ? dernier : null);
}

export function forme(t: TableauDto): FormeGraphique {
  if (t.chaleur) return 'CARTE';
  if (colonneGraphique(t) === null) return null;
  if (t.colonnes[0].titre === 'Mois') return 'MOIS';
  return t.lignes.length === 2 && t.colonnes.some((c) => c.titre === 'Part') ? 'PARTS' : 'BARRES';
}

/** Un taux se comprend mieux avec les deux nombres qui le composent. */
const RAPPORTS = [['Validés', 'Jugés'], ['Inscrits', 'Places'], ['Versé', 'Attendu'], ['Faites', 'Prévues'], ['Occupée', 'Ouverte']];

/** Ce que montre le graphique : un taux se lit sur 100, le reste sur la plus grande valeur, année précédente comprise. */
export function barres(t: TableauDto): BarreDto[] {
  const rang = colonneGraphique(t);
  if (rang === null) return [];
  const { titre, format } = t.colonnes[rang];
  const avant = t.colonnes.findIndex((c) => c.format === format && (c.titre === 'Année précédente' || c.titre === `${titre}, année précédente`));
  const part = t.colonnes.findIndex((c) => c.titre === 'Part');
  const rapport = RAPPORTS.map((r) => r.map((nom) => t.colonnes.findIndex((c) => c.titre === nom))).find((r) => format === 'TAUX' && !r.includes(-1));
  const nombre = (v: Valeur | undefined) => Math.max(0, Number(v ?? 0));
  const max = Math.max(0, ...t.lignes.flatMap((l) => [nombre(l.valeurs[rang]), avant < 0 ? 0 : nombre(l.valeurs[avant])]), format === 'TAUX' ? 100 : 0);
  const longueur = (v: Valeur | undefined) => (max ? (nombre(v) / max) * 100 : 0);
  return t.lignes.map(({ valeurs: v, lien }) => {
    const precedent = avant < 0 ? null : v[avant];
    const ecart = evolution({ format, valeur: v[rang], precedent } as ChiffreDto);
    return {
      libelle: formater(v[0], t.colonnes[0].format) + precision(t.colonnes[1].titre, v[1]),
      detail: rapport ? `${t.colonnes[rapport[0]].titre} : ${formater(v[rapport[0]], t.colonnes[rapport[0]].format)} sur ${formater(v[rapport[1]], t.colonnes[rapport[1]].format)}`
        : part < 0 ? '' : formater(v[part], 'TAUX'),
      lien,
      valeur: formater(v[rang], format),
      court: nombre(v[rang]).toLocaleString('fr-FR', { notation: 'compact', maximumFractionDigits: 1 }),
      longueur: longueur(v[rang]),
      precedent: precedent === null ? null : formater(precedent, format),
      longueurPrecedente: longueur(precedent),
      ecart: ecart === 'comme' ? '=' : ecart,
    };
  });
}

function precision(titre: string, valeur: Valeur): string {
  if (titre === 'Semestre') return `, semestre ${valeur}`;
  return titre === "Année d'études" ? `, ${valeur === 1 ? '1re' : `${valeur}e`} année` : '';
}
