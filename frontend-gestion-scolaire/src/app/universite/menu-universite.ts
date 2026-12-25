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
 */
export const MENU_UNIVERSITE: RouteInfo[] = [
  titre('UNIVERSITÉ'),
  lien('/dashboard/main', 'Tableau de bord', 'monitor'),
  titre('STRUCTURE ACADÉMIQUE'),
  lien('/universite/structure', 'Facultés et départements', 'briefcase'),
  lien('/universite/formations', 'Formations', 'award'),
  lien('/universite/maquettes', 'Maquettes LMD', 'layers'),
  lien('/ecole/annees-scolaires', 'Années académiques', 'calendar'),
  titre('ÉTUDIANTS'),
  lien('/ecole/eleves', 'Étudiants', 'users'),
  lien('/ecole/inscriptions', 'Inscriptions', 'clipboard'),
  lien('/ecole/niveaux', 'Niveaux', 'bar-chart'),
  lien('/ecole/classes', 'Groupes', 'grid'),
  lien('/ecole/cartes-eleves', "Cartes d'étudiant", 'credit-card'),
  titre('ENSEIGNEMENT'),
  lien('/ecole/enseignants', 'Enseignants', 'user-check'),
  lien('/ecole/salles', 'Salles', 'map-pin'),
  lien('/ecole/emploi-du-temps', 'Emploi du temps', 'clock'),
  titre('FINANCES'),
  lien('/ecole/paiements-scolarite', 'Frais et paiements', 'dollar-sign'),
  lien('/ecole/depenses', 'Dépenses', 'trending-down'),
  titre('ADMINISTRATION'),
  lien('/ecole/utilisateurs', 'Utilisateurs', 'user-plus'),
  lien('/ecole/vitrine', 'Site vitrine', 'globe'),
];
