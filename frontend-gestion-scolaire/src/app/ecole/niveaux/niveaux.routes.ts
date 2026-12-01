import { Route } from '@angular/router';
import { NiveauListComponent } from './list/niveau-list.component';
import { NiveauFormComponent } from './form/niveau-form.component';

export const NIVEAUX_ROUTE: Route[] = [
  { path: '', component: NiveauListComponent },
  { path: 'nouveau', component: NiveauFormComponent },
  { path: ':id', component: NiveauFormComponent },
];
