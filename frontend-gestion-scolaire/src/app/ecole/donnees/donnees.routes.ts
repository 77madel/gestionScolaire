import { Route } from '@angular/router';
import { DemandesDonneesComponent } from './demandes-donnees.component';
import { DureesDonneesComponent } from './durees-donnees.component';
import { IncidentsDonneesComponent } from './incidents-donnees.component';
import { InformationDonneesComponent } from './information-donnees.component';

export const DONNEES_ECOLE_ROUTE: Route[] = [
  { path: '', component: DemandesDonneesComponent },
  { path: 'durees', component: DureesDonneesComponent },
  { path: 'information', component: InformationDonneesComponent },
  { path: 'incidents', component: IncidentsDonneesComponent },
];
