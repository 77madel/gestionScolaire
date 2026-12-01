import { Route } from '@angular/router';
import { CoursListeComponent } from './cours-liste.component';
import { CoursDetailComponent } from './cours-detail.component';

export const ESPACE_ELEVE_COURS_ROUTE: Route[] = [
  { path: '', component: CoursListeComponent },
  { path: ':id', component: CoursDetailComponent },
];
