import { inject } from '@angular/core';
import { Route, Router } from '@angular/router';
import { DroitsEcoleService, Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { BilletsComponent } from './billets.component';
import { ConseilDisciplineComponent } from './conseil-discipline.component';
import { EntreesComponent } from './entrees.component';
import { FaitsComponent } from './faits.component';
import { ManuelsComponent } from './manuels.component';
import { ReglagesVieScolaireComponent } from './reglages-vie-scolaire.component';

const direction = [Role.ADMINISTRATEUR];

/** Qui ne voit pas la discipline entre par la première page qui lui est ouverte. */
const entree = () => {
  const droits = inject(DroitsEcoleService), routeur = inject(Router);
  return droits.peut('DISCIPLINE_VOIR') || routeur.createUrlTree(['/ecole/vie-scolaire', droits.peut('BILLETS') ? 'entrees' : 'manuels']);
};

export const VIE_SCOLAIRE_ROUTE: Route[] = [
  { path: '', component: FaitsComponent, canActivate: [entree] },
  { path: 'conseil', component: ConseilDisciplineComponent, canActivate: [RoleGuard], data: { roles: direction, droits: ['DISCIPLINE_VOIR'] } },
  { path: 'billets', component: BilletsComponent, canActivate: [RoleGuard], data: { roles: direction, droits: ['BILLETS'] } },
  { path: 'entrees', component: EntreesComponent, canActivate: [RoleGuard], data: { roles: direction, droits: ['BILLETS'] } },
  { path: 'manuels', component: ManuelsComponent, canActivate: [RoleGuard], data: { roles: direction, droits: ['MANUELS'] } },
  { path: 'reglages', component: ReglagesVieScolaireComponent, canActivate: [RoleGuard], data: { roles: direction } },
];
