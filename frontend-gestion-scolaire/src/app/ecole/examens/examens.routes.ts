import { Route } from '@angular/router';
import { ExamenComponent } from './examen.component';
import { ExamensComponent } from './examens.component';

export const EXAMENS_ROUTE: Route[] = [
  { path: '', component: ExamensComponent },
  { path: ':id', component: ExamenComponent },
];
