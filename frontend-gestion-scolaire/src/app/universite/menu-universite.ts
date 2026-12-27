import { Role } from '../core/models/api/enums';
import type { RouteInfo } from '../layout/sidebar/sidebar.metadata';

function titre(title: string): RouteInfo {
  return { path: '', title, iconType: '', icon: '', class: '', groupTitle: true, badge: '', badgeClass: '', submenu: [] };
}

function lien(path: string, title: string, icon: string): RouteInfo {
  return { path, title, iconType: 'feather', icon, class: '', groupTitle: false, badge: '', badgeClass: '', submenu: [] };
}

const COURS = '/universite/cours';
const AVIS = '/universite/avis';
const DIRECTION_SEULE = ['/universite/securite', '/universite/sessions', '/universite/journal'];
const ETATS_VACATION = '/universite/etats-vacation';

/**
 * Menu du personnel d'une université, à la place de assets/data/routes.json (écoles). Les écrans
 * communs /ecole/** y restent tant que leur version universitaire n'existe pas ; ceux qui n'ont pas
 * de sens au supérieur (périodes, bulletins, examens nationaux, tuteurs...) n'y sont pas.
 * Les frais d'inscription se fixent dans l'année académique ; un paiement se saisit sur la fiche d'inscription.
 */
export const MENU_UNIVERSITE: RouteInfo[] = [
  titre('UNIVERSITÉ'),
  lien('/dashboard/main', 'Tableau de bord', 'monitor'),
  lien('/universite/statistiques', 'Statistiques', 'bar-chart'),
  titre('STRUCTURE ACADÉMIQUE'),
  lien('/universite/structure', 'Facultés et départements', 'briefcase'),
  lien('/universite/formations', 'Formations', 'award'),
  lien('/universite/maquettes', 'Maquettes LMD', 'layers'),
  lien('/universite/annees', 'Années académiques', 'calendar'),
  titre('ÉTUDIANTS'),
  lien('/universite/admissions', 'Admissions', 'user-plus'),
  lien('/universite/inscriptions', 'Inscriptions', 'clipboard'),
  lien('/ecole/eleves', 'Étudiants', 'users'),
  lien('/universite/groupes', 'Groupes', 'grid'),
  lien('/universite/cartes', "Cartes d'étudiant", 'credit-card'),
  lien('/universite/departs', 'Sorties et suspensions', 'log-out'),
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
  lien(AVIS, 'Avis des étudiants', 'thumbs-up'),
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
  lien('/universite/paiements-mobiles', 'Paiements mobiles', 'smartphone'),
  lien('/universite/encaissements', 'Export comptable', 'book'),
  lien(ETATS_VACATION, 'États de vacation', 'credit-card'),
  lien('/universite/reglages-finances', 'Réglages des finances', 'sliders'),
  lien('/ecole/depenses', 'Dépenses', 'trending-down'),
  titre('ADMINISTRATION'),
  lien('/ecole/utilisateurs', 'Utilisateurs', 'user-plus'),
  lien('/ecole/vitrine', 'Site vitrine', 'globe'),
  lien('/universite/securite', 'Sécurité', 'shield'),
  lien('/universite/sessions', 'Sessions ouvertes', 'monitor'),
  lien('/universite/journal', 'Journal des actions', 'list'),
];

/** La scolarité ne suit ni le contenu des cours ni les avis des étudiants : c'est le responsable pédagogique, qui ne voit pas les paiements des enseignants. */
export function menuUniversite(role: Role): RouteInfo[] {
  return MENU_UNIVERSITE.filter((m) => (!DIRECTION_SEULE.includes(m.path) || role === Role.ADMINISTRATEUR) && ((m.path !== COURS && m.path !== AVIS) || role !== Role.SECRETARIAT) && (m.path !== ETATS_VACATION || role !== Role.RESPONSABLE_PEDAGOGIQUE));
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
];

export const MENU_BIBLIOTHECAIRE: RouteInfo[] = [
  titre('BIBLIOTHÈQUE'),
  lien('/universite/bibliotheque', 'Catalogue', 'book'),
  lien('/universite/prets', 'Prêts et retours', 'repeat'),
  lien('/universite/reglages-bibliotheque', 'Règles de prêt', 'sliders'),
];
