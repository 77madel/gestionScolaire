import { Route } from '@angular/router';
import { Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { DecisionsClasseComponent } from './decisions-classe.component';
import { DecisionsComponent } from './decisions.component';
import { OrientationComponent } from './orientation.component';
import { ReglagesPassageComponent } from './reglages-passage.component';

export const DECISIONS_FIN_ANNEE_ROUTE: Route[] = [
  { path: '', component: DecisionsComponent },
  { path: 'classe/:classeId', component: DecisionsClasseComponent },
  { path: 'orientation', component: OrientationComponent },
  { path: 'reglages', component: ReglagesPassageComponent, canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR] } },
];
