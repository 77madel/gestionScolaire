import { Route } from '@angular/router';
import { Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { AnneesCompareesComponent } from './annees.component';
import { EtatsComponent } from './etats.component';
import { ReglagesStatistiquesComponent } from './reglages-statistiques.component';
import { ResultatsComponent } from './resultats.component';

export const STATISTIQUES_ECOLE_ROUTE: Route[] = [
  { path: '', component: ResultatsComponent },
  { path: 'annees', component: AnneesCompareesComponent },
  { path: 'etats', component: EtatsComponent },
  { path: 'reglages', component: ReglagesStatistiquesComponent, canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR] } },
];
