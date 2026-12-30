import { inject } from '@angular/core';
import { Route, Router } from '@angular/router';
import { DroitsEcoleService, Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { AbsencesPersonnelComponent } from './absences-personnel.component';
import { EcheancesPersonnelComponent } from './echeances-personnel.component';
import { HeuresPersonnelComponent } from './heures-personnel.component';

const roles = [Role.ADMINISTRATEUR, Role.RESPONSABLE_PEDAGOGIQUE];

/** Qui ne voit pas les heures entre par la première page qui lui est ouverte. */
const entree = () => {
  const droits = inject(DroitsEcoleService), routeur = inject(Router);
  return droits.peut('HEURES_VOIR') || routeur.createUrlTree(['/ecole/personnel', droits.peut('ENSEIGNANTS_ABSENCES') ? 'absences' : 'echeances']);
};

export const PERSONNEL_ECOLE_ROUTE: Route[] = [
  { path: '', component: HeuresPersonnelComponent, canActivate: [entree] },
  { path: 'absences', component: AbsencesPersonnelComponent, canActivate: [RoleGuard], data: { roles, droits: ['ENSEIGNANTS_ABSENCES'] } },
  { path: 'echeances', component: EcheancesPersonnelComponent, canActivate: [RoleGuard], data: { roles, droits: ['ENSEIGNANTS_GERER'] } },
];
