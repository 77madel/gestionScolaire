import { Route } from '@angular/router';
import { Role } from '@core';
import { RoleGuard } from '../../core/guard/role.guard';
import { AnnoncesEcoleComponent } from './annonces.component';
import { HistoriqueMessagesComponent } from './historique.component';
import { ReglagesMessagesComponent } from './reglages-messages.component';
import { RendezVousEcoleComponent } from './rendez-vous.component';

export const MESSAGES_ECOLE_ROUTE: Route[] = [
  { path: '', component: AnnoncesEcoleComponent },
  { path: 'rendez-vous', component: RendezVousEcoleComponent },
  { path: 'historique', component: HistoriqueMessagesComponent },
  { path: 'reglages', canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR] }, component: ReglagesMessagesComponent },
];
