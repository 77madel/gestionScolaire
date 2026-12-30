import { Route } from '@angular/router';
import { Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { BulletinsClasseComponent } from './bulletins-classe.component';
import { BulletinsComponent } from './bulletins.component';
import { BulletinsRetenusComponent } from './bulletins-retenus.component';
import { ReglagesBulletinsComponent } from './reglages-bulletins.component';

const DIRECTION = { canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR] } };

export const BULLETINS_ROUTE: Route[] = [
  { path: '', component: BulletinsComponent },
  { path: 'classe/:classeId/:periodeId', component: BulletinsClasseComponent },
  { path: 'retenus', component: BulletinsRetenusComponent, ...DIRECTION },
  { path: 'reglages', component: ReglagesBulletinsComponent, ...DIRECTION },
];
