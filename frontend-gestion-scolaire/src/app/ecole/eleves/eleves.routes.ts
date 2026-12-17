import { Route } from '@angular/router';
import { EleveListComponent } from './list/eleve-list.component';
import { EleveFormComponent } from './form/eleve-form.component';
import { EleveImportComponent } from './import/eleve-import.component';
import { EleveFicheComponent } from './fiche/eleve-fiche.component';

export const ELEVES_ROUTE: Route[] = [
  { path: '', component: EleveListComponent },
  { path: 'nouveau', component: EleveFormComponent },
  { path: 'import', component: EleveImportComponent },
  { path: ':id/fiche', component: EleveFicheComponent },
  { path: ':id', component: EleveFormComponent },
];
