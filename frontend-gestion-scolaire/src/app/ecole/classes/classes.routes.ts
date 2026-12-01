import { Route } from '@angular/router';
import { ClasseListComponent } from './list/classe-list.component';
import { ClasseFormComponent } from './form/classe-form.component';

export const CLASSES_ROUTE: Route[] = [
  { path: '', component: ClasseListComponent },
  { path: 'nouveau', component: ClasseFormComponent },
  { path: ':id', component: ClasseFormComponent },
];
