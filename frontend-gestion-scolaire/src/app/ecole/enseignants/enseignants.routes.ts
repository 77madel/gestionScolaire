import { Route } from '@angular/router';
import { EnseignantListComponent } from './list/enseignant-list.component';
import { EnseignantFormComponent } from './form/enseignant-form.component';
import { EnseignantFicheComponent } from './fiche/enseignant-fiche.component';

export const ENSEIGNANTS_ROUTE: Route[] = [
  { path: '', component: EnseignantListComponent },
  { path: 'nouveau', component: EnseignantFormComponent },
  { path: ':id/fiche', component: EnseignantFicheComponent },
  { path: ':id', component: EnseignantFormComponent },
];
