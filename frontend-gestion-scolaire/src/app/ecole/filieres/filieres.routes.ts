import { Route } from '@angular/router';
import { FiliereListComponent } from './list/filiere-list.component';
import { FiliereFormComponent } from './form/filiere-form.component';

export const FILIERES_ROUTE: Route[] = [
  { path: '', component: FiliereListComponent },
  { path: 'nouveau', component: FiliereFormComponent },
  { path: ':id', component: FiliereFormComponent },
];
