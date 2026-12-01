import { Route } from '@angular/router';
import { EnseignantListComponent } from './list/enseignant-list.component';
import { EnseignantFormComponent } from './form/enseignant-form.component';

export const ENSEIGNANTS_ROUTE: Route[] = [
  { path: '', component: EnseignantListComponent },
  { path: 'nouveau', component: EnseignantFormComponent },
  { path: ':id', component: EnseignantFormComponent },
];
