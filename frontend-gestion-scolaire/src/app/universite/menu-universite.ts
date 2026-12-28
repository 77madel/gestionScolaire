import { Role } from '../core/models/api/enums';
import type { Droit } from './droits/droits.model';
import type { RouteInfo } from '../layout/sidebar/sidebar.metadata';

function titre(title: string): RouteInfo {
  return { path: '', title, iconType: '', icon: '', class: '', groupTitle: true, badge: '', badgeClass: '', submenu: [] };
}

function lien(path: string, title: string, icon: string): RouteInfo {
  return { path, title, iconType: 'feather', icon, class: '', groupTitle: false, badge: '', badgeClass: '', submenu: [] };
}

const COURS = '/universite/cours';

/** Droits dont un seul suffit pour voir l'onglet. Un onglet absent d'ici n'est montré qu'à la direction. */
const DROITS_DE: Record<string, Droit[]> = {
  '/universite/statistiques': ['STATISTIQUES_VOIR'],
  '/universite/structure': ['STRUCTURE_GERER'],
  '/universite/formations': ['STRUCTURE_GERER', 'MAQUETTES_GERER', 'MAQUETTES_VALIDER'],
  '/universite/maquettes': ['MAQUETTES_GERER', 'MAQUETTES_VALIDER'],
  '/universite/annees': ['ANNEES_GERER', 'ANNEES_OUVRIR'],
  '/universite/admissions': ['ADMISSIONS_VOIR'],
  '/universite/inscriptions': ['INSCRIPTIONS_VOIR'],
  '/universite/etudiants': ['INSCRIPTIONS_VOIR'],
  '/universite/pieces': ['ETUDIANTS_MODIFIER'],
  '/universite/sanctions': ['SANCTIONS_GERER'],
  '/universite/doublons': ['DOUBLONS_SIGNALER'],
  '/universite/archives': ['DOSSIERS_ARCHIVER'],
  '/universite/groupes': ['GROUPES_GERER'],
  '/universite/cartes': ['CARTES_VOIR'],
  '/universite/departs': ['DEPARTS_VOIR'],
  '/universite/garants': ['GARANTS_GERER'],
  '/universite/demandes': ['DEMANDES_TRAITER'],
  '/universite/stages': ['STAGES_VOIR'],
  '/universite/memoires': ['MEMOIRES_VOIR'],
  '/universite/bibliotheque': ['BIBLIOTHEQUE_GERER'],
  '/universite/prets': ['BIBLIOTHEQUE_GERER'],
  '/ecole/enseignants': ['ENSEIGNANTS_GERER', 'CONTRATS_GERER'],
  '/universite/affectations': ['AFFECTATIONS_GERER'],
  '/universite/vacations': ['VACATIONS_VOIR'],
  '/universite/heures': ['VACATIONS_VOIR'],
  '/universite/avis': ['ENQUETES_GERER'],
  '/ecole/salles': ['SALLES_GERER'],
  '/universite/emploi-du-temps': ['PLANNING_GERER'],
  '/universite/jours-feries': ['PLANNING_GERER', 'FERIES_GERER'],
  [COURS]: ['COURS_VOIR'],
  '/ecole/appel': ['PRESENCES_VOIR'],
  '/universite/assiduite': ['PRESENCES_VOIR'],
  '/universite/justificatifs': ['PRESENCES_VOIR'],
  '/ecole/evaluations': ['NOTES_VOIR'],
  '/universite/examens': ['EXAMENS_GERER'],
  '/universite/moyennes': ['NOTES_VOIR'],
  '/universite/corrections': ['NOTES_VOIR'],
  '/universite/jurys': ['JURYS_VOIR'],
  '/universite/diplomes': ['DIPLOMES_VOIR'],
  '/universite/finances': ['FINANCES_VOIR'],
  '/universite/caisse': ['FINANCES_VOIR'],
  '/universite/remises': ['FINANCES_VOIR'],
  '/universite/paiements-mobiles': ['MOBILES_RAPPROCHER'],
  '/universite/encaissements': ['FINANCES_VOIR'],
  '/universite/etats-vacation': ['ETATS_PAYER'],
  '/ecole/depenses': ['DEPENSES_GERER'],
  '/ecole/vitrine': ['VITRINE_GERER'],
  '/universite/annonces': ['ANNONCES_PUBLIER'],
  '/universite/messages': ['MESSAGES_VOIR'],
  '/universite/journal': ['JOURNAL_VOIR'],
};
const ACCUEIL = '/dashboard/main';

/**
 * Menu du personnel d'une université, à la place de assets/data/routes.json (écoles). Les écrans
 * communs /ecole/** y restent tant que leur version universitaire n'existe pas ; ceux qui n'ont pas
 * de sens au supérieur (périodes, bulletins, examens nationaux, tuteurs...) n'y sont pas.
 * Les frais d'inscription se fixent dans l'année académique ; un paiement se saisit sur la fiche d'inscription.
 */
export const MENU_UNIVERSITE: RouteInfo[] = [
  titre('UNIVERSITÉ'),
  lien(ACCUEIL, 'Tableau de bord', 'monitor'),
  lien('/universite/statistiques', 'Statistiques', 'bar-chart'),
  titre('STRUCTURE ACADÉMIQUE'),
  lien('/universite/structure', 'Facultés et départements', 'briefcase'),
  lien('/universite/formations', 'Formations', 'award'),
  lien('/universite/maquettes', 'Maquettes LMD', 'layers'),
  lien('/universite/annees', 'Années académiques', 'calendar'),
  titre('ÉTUDIANTS'),
  lien('/universite/admissions', 'Admissions', 'user-plus'),
  lien('/universite/inscriptions', 'Inscriptions', 'clipboard'),
  lien('/universite/etudiants', 'Étudiants', 'users'),
  lien('/universite/groupes', 'Groupes', 'grid'),
  lien('/universite/cartes', "Cartes d'étudiant", 'credit-card'),
  lien('/universite/departs', 'Sorties et suspensions', 'log-out'),
  lien('/universite/garants', 'Garants', 'shield'),
  lien('/universite/pieces', 'Pièces à renouveler', 'file-text'),
  lien('/universite/sanctions', 'Sanctions', 'alert-triangle'),
  lien('/universite/doublons', 'Dossiers en double', 'copy'),
  lien('/universite/archives', 'Archivage', 'archive'),
  lien('/universite/demandes', 'Demandes et réclamations', 'message-square'),
  titre('STAGES ET MÉMOIRES'),
  lien('/universite/stages', 'Stages et entreprises', 'briefcase'),
  lien('/universite/memoires', 'Mémoires et soutenances', 'book-open'),
  titre('BIBLIOTHÈQUE'),
  lien('/universite/bibliotheque', 'Catalogue', 'book'),
  lien('/universite/prets', 'Prêts et retours', 'repeat'),
  titre('ENSEIGNEMENT'),
  lien('/ecole/enseignants', 'Enseignants', 'user-check'),
  lien('/universite/affectations', 'Affectations et volumes', 'link'),
  lien('/universite/vacations', 'Service et contrats', 'folder'),
  lien('/universite/heures', 'Contrôle des heures', 'check-circle'),
  lien('/universite/avis', 'Avis des étudiants', 'thumbs-up'),
  lien('/ecole/salles', 'Salles', 'map-pin'),
  lien('/universite/emploi-du-temps', 'Emploi du temps', 'clock'),
  lien('/universite/jours-feries', 'Jours fériés, indisponibilités', 'sun'),
  lien(COURS, 'Cours et cahiers de textes', 'book-open'),
  lien('/ecole/appel', 'Appel', 'check-square'),
  lien('/universite/assiduite', 'Assiduité', 'activity'),
  lien('/universite/justificatifs', 'Justificatifs', 'file-text'),
  titre('ÉVALUATIONS'),
  lien('/ecole/evaluations', 'Évaluations et notes', 'edit-3'),
  lien('/universite/examens', 'Examens', 'calendar'),
  lien('/universite/moyennes', 'Moyennes et rattrapage', 'bar-chart-2'),
  lien('/universite/corrections', 'Corrections de notes', 'refresh-cw'),
  lien('/universite/jurys', 'Jurys et relevés', 'award'),
  lien('/universite/diplomes', 'Attestations et diplômes', 'file'),
  lien('/universite/regles-evaluation', "Règles d'évaluation", 'sliders'),
  titre('FINANCES'),
  lien('/universite/finances', 'Paiements et impayés', 'dollar-sign'),
  lien('/universite/caisse', 'Caisse', 'inbox'),
  lien('/universite/remises', 'Bourses et remises', 'percent'),
  lien('/universite/paiements-mobiles', 'Relevés mobiles et banque', 'smartphone'),
  lien('/universite/encaissements', 'Export comptable', 'book'),
  lien('/universite/etats-vacation', 'États de vacation', 'credit-card'),
  lien('/universite/reglages-finances', 'Réglages des finances', 'sliders'),
  lien('/ecole/depenses', 'Dépenses', 'trending-down'),
  titre('MESSAGES'),
  lien('/universite/annonces', 'Annonces', 'volume-2'),
  lien('/universite/messages', 'Messages envoyés', 'send'),
  lien('/universite/reglages-messages', 'Modèles de messages', 'sliders'),
  titre('ADMINISTRATION'),
  lien('/ecole/utilisateurs', 'Utilisateurs', 'user-plus'),
  lien('/universite/droits', 'Rôles et droits', 'key'),
  lien('/ecole/vitrine', 'Site vitrine', 'globe'),
  lien('/universite/securite', 'Sécurité', 'shield'),
  lien('/universite/sessions', 'Sessions ouvertes', 'monitor'),
  lien('/universite/journal', 'Journal des actions', 'list'),
];

/** L'onglet est-il ouvert à ce compte ? La direction les a tous. */
export function ongletOuvert(chemin: string, role: Role | undefined, peut: (droit: Droit) => boolean): boolean {
  return role === Role.ADMINISTRATEUR || chemin === ACCUEIL || !!DROITS_DE[chemin]?.some(peut);
}

/** Menu d'un compte du personnel, selon ses droits ; un groupe sans écran n'est pas montré. */
export function menuUniversite(role: Role, peut: (droit: Droit) => boolean): RouteInfo[] {
  return MENU_UNIVERSITE.filter((m) => m.groupTitle || ongletOuvert(m.path, role, peut))
    .filter((m, i, menu) => !m.groupTitle || (i + 1 < menu.length && !menu[i + 1].groupTitle));
}

/** Menus de l'enseignant et de l'étudiant d'une université : sans les écrans de l'école qui n'y ont pas de données. */
export const MENU_ENSEIGNANT_UNIVERSITE: RouteInfo[] = [
  lien('/espace-enseignant/tableau-de-bord', 'Tableau de bord', 'home'),
  lien('/espace-enseignant/emploi-du-temps', 'Emploi du temps', 'clock'),
  lien(COURS, 'Mes cours', 'folder'),
  lien('/ecole/appel', 'Appel', 'check-square'),
  lien('/espace-enseignant/heures', 'Mes heures', 'check-circle'),
  lien('/espace-enseignant/avis', 'Avis des étudiants', 'thumbs-up'),
  lien('/ecole/evaluations', 'Évaluations et notes', 'edit-3'),
  lien('/universite/jurys', 'Jurys', 'award'),
  lien('/universite/memoires', 'Mémoires et soutenances', 'book-open'),
  lien('/universite/ma-bibliotheque', 'Bibliothèque', 'book'),
  lien('/universite/demandes', 'Contestations de notes', 'message-square'),
];

export const MENU_ETUDIANT: RouteInfo[] = [
  lien('/espace-eleve/dossier', 'Dossier', 'user'),
  lien('/espace-eleve/emploi-du-temps', 'Emploi du temps', 'clock'),
  lien('/espace-eleve/cours', 'Mes cours', 'folder'),
  lien('/espace-eleve/avis', 'Mon avis sur les cours', 'thumbs-up'),
  lien('/espace-eleve/absences', 'Absences', 'calendar'),
  lien('/espace-eleve/bulletins', 'Évaluations et résultats', 'edit-3'),
  lien('/espace-eleve/paiements', 'Paiements', 'dollar-sign'),
  lien('/espace-eleve/memoire', 'Stage et mémoire', 'book-open'),
  lien('/espace-eleve/bibliotheque', 'Bibliothèque', 'book'),
  lien('/espace-eleve/demandes', 'Demandes et réclamations', 'message-square'),
  lien('/espace-eleve/garants', 'Mon garant', 'shield'),
];

/** Le garant n'a qu'un écran, à l'adresse où l'école accueille ses parents. */
export const MENU_GARANT: RouteInfo[] = [lien('/espace-eleve/dossier', 'Suivi des études', 'user')];

export const MENU_BIBLIOTHECAIRE: RouteInfo[] = [
  titre('BIBLIOTHÈQUE'),
  lien('/universite/bibliotheque', 'Catalogue', 'book'),
  lien('/universite/prets', 'Prêts et retours', 'repeat'),
  lien('/universite/reglages-bibliotheque', 'Règles de prêt', 'sliders'),
];
