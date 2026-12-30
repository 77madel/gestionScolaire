import { StatutDossier } from '../models/api/enums';

export type TypeFrais = 'FRAIS_INSCRIPTION' | 'TRANCHE_SCOLARITE' | 'TENUE' | 'EXAMEN' | 'COTISATION_APE' | 'AUTRE';
export type ModePaiement = 'ESPECES' | 'CHEQUE' | 'VIREMENT' | 'ORANGE_MONEY' | 'MOOV_MONEY' | 'WAVE' | 'AUTRE_MOBILE';
export type TypeRemise = 'REMISE' | 'BOURSE' | 'FRATRIE' | 'ETAT' | 'ONG' | 'PARRAIN';
export type StatutRemise = 'DEMANDEE' | 'ACCORDEE' | 'REFUSEE' | 'RETIREE';
export type StatutCaisse = 'OUVERTE' | 'COMPTEE' | 'VALIDEE';

export const FRAIS: Record<TypeFrais, string> = {
  FRAIS_INSCRIPTION: "Frais d'inscription", TRANCHE_SCOLARITE: 'Scolarité', TENUE: 'Tenue', EXAMEN: "Frais d'examen", COTISATION_APE: 'Cotisation APE', AUTRE: 'Autres frais',
};
export const MODES: Record<ModePaiement, string> = {
  ESPECES: 'Espèces', CHEQUE: 'Chèque', VIREMENT: 'Virement', ORANGE_MONEY: 'Orange Money', MOOV_MONEY: 'Moov Money', WAVE: 'Wave', AUTRE_MOBILE: 'Autre paiement mobile',
};
export const REMISES: Record<TypeRemise, string> = {
  REMISE: 'Remise', BOURSE: "Bourse de l'école", FRATRIE: 'Réduction de fratrie', ETAT: "Pris en charge par l'État", ONG: 'Pris en charge par une ONG', PARRAIN: 'Pris en charge par un parrain',
};
export const STATUTS_REMISE: Record<StatutRemise, { libelle: string; badge: string }> = {
  DEMANDEE: { libelle: 'Attend la direction', badge: 'badge-statut badge-statut--orange' },
  ACCORDEE: { libelle: 'Accordée', badge: 'badge-statut badge-statut--vert' },
  REFUSEE: { libelle: 'Refusée', badge: 'badge-statut badge-statut--rouge' },
  RETIREE: { libelle: 'Retirée', badge: 'badge-statut badge-statut--gris' },
};
export const STATUTS_CAISSE: Record<StatutCaisse, { libelle: string; badge: string }> = {
  OUVERTE: { libelle: 'À compter', badge: 'badge-statut badge-statut--orange' },
  COMPTEE: { libelle: 'Attend un contrôle', badge: 'badge-statut badge-statut--bleu' },
  VALIDEE: { libelle: 'Contrôlée', badge: 'badge-statut badge-statut--vert' },
};
export const cles = <T extends string>(libelles: Record<T, unknown>) => Object.keys(libelles) as T[];
/** Un organisme paie à la place de la famille. */
export const estPriseEnCharge = (type: TypeRemise) => type === 'ETAT' || type === 'ONG' || type === 'PARRAIN';

export interface AnnexeDto { type: TypeFrais; libelle: string | null; montant: number | null; dateEcheance: string | null }
export interface TrancheDto { libelle: string; dateEcheance: string; montant: number | null }

/** Portée : un niveau, une filière de ce niveau, ou une classe. */
export interface TarifDto {
  id?: string;
  niveauId: string | null;
  niveau?: string;
  filiereId: string | null;
  filiere?: string | null;
  classeId: string | null;
  classe?: string | null;
  anneeScolaireId: string;
  montantFraisInscription: number | null;
  montantScolariteAnnuelle: number | null;
  annexes: AnnexeDto[];
  tranches: TrancheDto[];
}

/** brut : le tarif ; du : ce qui reste à la charge de la famille après réductions. */
export interface PosteDto { type: TypeFrais; brut: number; reductions: number; du: number; paye: number; reste: number }
export interface EcheanceDto { type: TypeFrais; libelle: string; dateEcheance: string; montant: number; reste: number; depassee: boolean; couverte: boolean }
export interface PriseEnChargeDto { id: string; type: TypeRemise; organisme: string; frais: TypeFrais; montant: number; paye: number; reste: number }

export interface SituationPaiementDto {
  eleveId: string;
  anneeScolaireId: string;
  inscriptionId: string | null;
  statutInscription: StatutDossier | null;
  classe: string | null;
  postes: PosteDto[];
  montantDuTotal: number;
  montantPayeTotal: number;
  resteAPayer: number;
  pourcentagePaye: number;
  /** Ce qui aurait déjà dû être payé. */
  exigible: number;
  enRetard: boolean;
  joursRetard: number;
  /** Aucun tarif pour cette classe : ce que doit l'élève est inconnu. */
  grilleTarifaireAbsente: boolean;
  echeancierConvenu: boolean;
  rappelsSuspendus: boolean;
  echeances: EcheanceDto[];
  prisesEnCharge: PriseEnChargeDto[];
}

export interface RecuDto {
  id: string;
  eleveId: string;
  eleve: string;
  anneeScolaireId: string;
  parts: { type: TypeFrais; montant: number }[];
  montant: number;
  mode: ModePaiement | null;
  reference: string | null;
  datePaiement: string;
  numeroRecu: string | null;
  encaissePar: string | null;
  organisme: string | null;
  annulationMotif: string | null;
  annulationDemandeePar: string | null;
  annulationDemandeeLe: string | null;
  /** Un paiement annulé garde son reçu mais ne compte plus. */
  annuleLe: string | null;
  remboursement: 'RENDU' | 'GARDE' | null;
  remboursementMotif: string | null;
  remboursementLe: string | null;
}

export interface EncaissementDto {
  eleveId: string;
  anneeScolaireId: string;
  type: TypeFrais | null;
  montant: number | null;
  mode: ModePaiement;
  reference: string | null;
  datePaiement: string;
  priseEnChargeId: string | null;
}

export interface RemiseDto {
  id: string;
  eleveId: string;
  eleve: string;
  classe: string;
  type: TypeRemise;
  frais: TypeFrais;
  montant: number;
  /** Ce que l'organisme a déjà versé. */
  paye: number;
  organisme: string | null;
  motif: string;
  statut: StatutRemise;
  demandePar: string | null;
  demandeLe: string;
  decidePar: string | null;
  decideLe: string | null;
  reponse: string | null;
}
export interface RemisesEleveDto { remises: RemiseDto[]; fratrie: string[]; proposition: number }
export interface RemiseSaisieDto { inscriptionId: string; type: TypeRemise; frais: TypeFrais; montant: number | null; organisme: string | null; motif: string }

export interface LigneCompteDto {
  eleveId: string;
  nom: string;
  prenom: string;
  matricule: string;
  classeId: string;
  classe: string;
  du: number;
  paye: number;
  reste: number;
  exigible: number;
  joursRetard: number;
  sansTarif: boolean;
  orienteEtat: boolean;
  resteOrganismes: number;
  /** A quitté l'école. */
  parti: boolean;
}

export interface CaisseDto {
  id: string;
  caissierId: string;
  caissier: string;
  jour: string;
  statut: StatutCaisse;
  nombre: number;
  attendu: number;
  compte: number | null;
  ecart: number | null;
  justification: string | null;
  compteeLe: string | null;
  valideePar: string | null;
  valideeLe: string | null;
  motifRenvoi: string | null;
}
export interface MaCaisseDto { jour: string; aujourdhui: CaisseDto | null; autres: { mode: ModePaiement; nombre: number; montant: number }[]; aCompter: CaisseDto[]; recentes: CaisseDto[] }
export interface CaisseDetailDto { caisse: CaisseDto; recus: RecuDto[] }
export interface ADeciderDto { remises: RemiseDto[]; annulations: RecuDto[]; remboursements: RecuDto[]; caisses: CaisseDto[] }

export interface ReglageFraisDto {
  rappelsActifs: boolean;
  rappelAvantJours: number;
  rappelApresJours: number;
  confirmerPaiement: boolean;
  comptageExige: boolean;
  fratriePourcentage: number;
  /** Des espèces peuvent être reçues sans réseau, avec une série de reçus par appareil. */
  caisseSansInternet: boolean;
  /** L'envoi de SMS est réglé sur le serveur. */
  smsPret: boolean;
}

export interface RecetteNiveauDto { niveauLibelle: string; totalDu: number; totalRecette: number; resteAPercevoir: number }
export interface StatistiqueFinanciereDto {
  anneeScolaireId: string;
  anneeLibelle: string;
  recettesParType: { type: TypeFrais; total: number }[];
  totalRecette: number;
  totalDu: number;
  resteAPercevoir: number;
  pourcentageRecouvrement: number;
  recettesParNiveau: RecetteNiveauDto[];
  historiqueAnnees: { anneeLibelle: string; totalRecette: number }[];
}

export const somme = (montants: (number | null | undefined)[]) => montants.reduce<number>((total, m) => total + (m ?? 0), 0);

/** Date du jour ici, et non à Londres. */
export const aujourdhui = () => iso(new Date());
const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

export type Rythme = 'UNE_FOIS' | 'TRIMESTRIEL' | 'MENSUEL';
const JOUR_ECHEANCE = 5;
const ARRONDI = 500;

/** Propose des tranches égales et rondes, le 5 du mois, pendant l'année ; la dernière porte le reste. */
export function decouper(total: number, annee: { dateDebut: string; dateFin: string }, rythme: Rythme): TrancheDto[] {
  const debut = new Date(`${annee.dateDebut}T00:00`);
  const pas = rythme === 'TRIMESTRIEL' ? 3 : 1;
  const max = rythme === 'UNE_FOIS' ? 1 : rythme === 'TRIMESTRIEL' ? 3 : 9;
  const dates: string[] = [];
  for (let n = 0; n < max; n++) {
    const date = iso(new Date(debut.getFullYear(), debut.getMonth() + 1 + n * pas, JOUR_ECHEANCE));
    if (date <= annee.dateFin) dates.push(date);
  }
  if (!dates.length) dates.push(annee.dateFin);
  if (total < dates.length) return [];
  const exacte = Math.floor(total / dates.length);
  const part = exacte >= ARRONDI * 4 ? Math.floor(exacte / ARRONDI) * ARRONDI : exacte;
  return dates.map((dateEcheance, i) => ({
    libelle: dates.length === 1 ? 'Scolarité' : rythme === 'MENSUEL' ? new Date(`${dateEcheance}T00:00`).toLocaleDateString('fr-FR', { month: 'long', year: 'numeric' }).replace(/^./, (l) => l.toUpperCase()) : `Tranche ${i + 1}`,
    dateEcheance,
    montant: i === dates.length - 1 ? total - part * i : part,
  }));
}
