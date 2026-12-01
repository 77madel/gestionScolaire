import { Route } from '@angular/router';
import { SalleListComponent } from './list/salle-list.component';
import { SalleFormComponent } from './form/salle-form.component';

export const SALLES_ROUTE: Route[] = [
  { path: '', component: SalleListComponent },
  { path: 'nouveau', component: SalleFormComponent },
  { path: ':id', component: SalleFormComponent },
];
