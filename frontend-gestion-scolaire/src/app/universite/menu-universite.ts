import type { RouteInfo } from '../layout/sidebar/sidebar.metadata';

function titre(title: string): RouteInfo {
  return { path: '', title, iconType: '', icon: '', class: '', groupTitle: true, badge: '', badgeClass: '', submenu: [] };
}

function lien(path: string, title: string, icon: string): RouteInfo {
  return { path, title, iconType: 'feather', icon, class: '', groupTitle: false, badge: '', badgeClass: '', submenu: [] };
}

/**
 * Menu du personnel d'une université, à la place de assets/data/routes.json (écoles). Les écrans
 * communs /ecole/** y restent tant que leur version universitaire n'existe pas ; ceux qui n'ont pas
 * de sens au supérieur (périodes, bulletins, examens nationaux, tuteurs...) n'y sont pas.
 * Les frais d'inscription se fixent dans l'année académique et se versent sur la fiche d'inscription.
 */
export const MENU_UNIVERSITE: RouteInfo[] = [
  titre('UNIVERSITÉ'),
  lien('/dashboard/main', 'Tableau de bord', 'monitor'),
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
  titre('ENSEIGNEMENT'),
  lien('/ecole/enseignants', 'Enseignants', 'user-check'),
  lien('/universite/affectations', 'Affectations et volumes', 'link'),
  lien('/ecole/salles', 'Salles', 'map-pin'),
  lien('/universite/emploi-du-temps', 'Emploi du temps', 'clock'),
  lien('/universite/jours-feries', 'Jours fériés, indisponibilités', 'sun'),
  lien('/ecole/appel', 'Appel', 'check-square'),
  lien('/universite/assiduite', 'Assiduité', 'activity'),
  lien('/universite/justificatifs', 'Justificatifs', 'file-text'),
  titre('FINANCES'),
  lien('/ecole/depenses', 'Dépenses', 'trending-down'),
  titre('ADMINISTRATION'),
  lien('/ecole/utilisateurs', 'Utilisateurs', 'user-plus'),
  lien('/ecole/vitrine', 'Site vitrine', 'globe'),
];
