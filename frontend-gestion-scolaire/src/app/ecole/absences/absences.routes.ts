import { Route } from '@angular/router';
import { Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { AbsencesATraiterComponent } from './a-traiter.component';
import { JourneeAbsencesComponent } from './journee.component';
import { ReglagesAbsencesComponent } from './reglages-absences.component';
import { AbsenceListComponent } from './list/absence-list.component';
import { AbsenceFormComponent } from './form/absence-form.component';
import { RecapitulatifAssiduiteComponent } from './recapitulatif/recapitulatif-assiduite.component';

export const ABSENCES_ROUTE: Route[] = [
  { path: '', component: JourneeAbsencesComponent },
  { path: 'a-traiter', component: AbsencesATraiterComponent },
  { path: 'eleve', component: AbsenceListComponent },
  { path: 'reglages', canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR] }, component: ReglagesAbsencesComponent },
  { path: 'nouveau', component: AbsenceFormComponent },
  { path: 'recapitulatif', component: RecapitulatifAssiduiteComponent },
  { path: ':id/modifier', component: AbsenceFormComponent },
];
