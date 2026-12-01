import { Route } from '@angular/router';
import { InscriptionListComponent } from './list/inscription-list.component';
import { InscriptionFormComponent } from './form/inscription-form.component';
import { FicheInscriptionComponent } from './fiche/fiche-inscription.component';

export const INSCRIPTIONS_ROUTE: Route[] = [
  { path: '', component: InscriptionListComponent },
  { path: 'nouveau', component: InscriptionFormComponent },
  { path: 'fiche/:id', component: FicheInscriptionComponent },
];
