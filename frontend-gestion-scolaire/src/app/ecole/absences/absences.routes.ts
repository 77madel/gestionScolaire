import { Route } from '@angular/router';
import { AbsenceListComponent } from './list/absence-list.component';
import { AbsenceFormComponent } from './form/absence-form.component';
import { RecapitulatifAssiduiteComponent } from './recapitulatif/recapitulatif-assiduite.component';

export const ABSENCES_ROUTE: Route[] = [
  { path: '', component: AbsenceListComponent },
  { path: 'nouveau', component: AbsenceFormComponent },
  { path: 'recapitulatif', component: RecapitulatifAssiduiteComponent },
  { path: ':id/modifier', component: AbsenceFormComponent },
];
