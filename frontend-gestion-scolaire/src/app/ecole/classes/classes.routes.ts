import { Route } from '@angular/router';
import { ClasseListComponent } from './list/classe-list.component';
import { RoleGuard } from '../../core/guard/role.guard';
import { RepartitionComponent } from './repartition/repartition.component';
import { ClasseFormComponent } from './form/classe-form.component';

export const CLASSES_ROUTE: Route[] = [
  { path: '', component: ClasseListComponent },
  { path: 'repartition', component: RepartitionComponent, canActivate: [RoleGuard], data: { droits: ['CLASSES_REPARTIR'] } },
  { path: 'nouveau', component: ClasseFormComponent },
  { path: ':id', component: ClasseFormComponent },
];
