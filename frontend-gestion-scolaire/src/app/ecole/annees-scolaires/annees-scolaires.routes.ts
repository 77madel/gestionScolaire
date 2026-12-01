import { Route } from '@angular/router';
import { AnneeScolaireListComponent } from './list/annee-scolaire-list.component';

export const ANNEES_SCOLAIRES_ROUTE: Route[] = [
  { path: '', component: AnneeScolaireListComponent },
];
