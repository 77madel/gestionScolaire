import { Route } from '@angular/router';
import { EvaluationListComponent } from './list/evaluation-list.component';
import { EvaluationFormComponent } from './form/evaluation-form.component';

export const EVALUATIONS_ROUTE: Route[] = [
  { path: '', component: EvaluationListComponent },
  { path: 'nouveau', component: EvaluationFormComponent },
];
