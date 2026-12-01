import { Route } from '@angular/router';
import { MatiereListComponent } from './list/matiere-list.component';
import { MatiereFormComponent } from './form/matiere-form.component';

export const MATIERES_ROUTE: Route[] = [
  { path: '', component: MatiereListComponent },
  { path: 'nouveau', component: MatiereFormComponent },
  { path: ':id', component: MatiereFormComponent },
];
