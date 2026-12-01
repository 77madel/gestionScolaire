import { Route } from '@angular/router';
import { TuteurListComponent } from './list/tuteur-list.component';

export const TUTEURS_ROUTE: Route[] = [
  { path: '', component: TuteurListComponent },
];
