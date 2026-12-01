import { Route } from '@angular/router';
import { BulletinListComponent } from './bulletin-list.component';

export const BULLETINS_ROUTE: Route[] = [
  { path: '', component: BulletinListComponent },
];
