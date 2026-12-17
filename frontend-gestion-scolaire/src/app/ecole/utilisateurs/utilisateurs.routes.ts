import { Route } from '@angular/router';
import { UtilisateurListComponent } from './list/utilisateur-list.component';
import { UtilisateurFormComponent } from './form/utilisateur-form.component';

export const UTILISATEURS_ROUTE: Route[] = [
  { path: '', component: UtilisateurListComponent },
  { path: 'nouveau', component: UtilisateurFormComponent },
  { path: 'editer/:id', component: UtilisateurFormComponent },
];
