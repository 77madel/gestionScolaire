import { Route } from '@angular/router';
import { EtablissementListComponent } from './list/etablissement-list.component';
import { EtablissementFormComponent } from './form/etablissement-form.component';
import { EtablissementEditionComponent } from './edition/etablissement-edition.component';

export const PLATEFORME_ETABLISSEMENTS_ROUTE: Route[] = [
  { path: '', component: EtablissementListComponent },
  { path: 'nouveau', component: EtablissementFormComponent },
  { path: ':id', component: EtablissementEditionComponent },
];
