import { Route } from '@angular/router';
import { RoleGuard } from '@core/guard/role.guard';
import { Role } from '@core';
import { InscriptionListComponent } from './list/inscription-list.component';
import { InscriptionFormComponent } from './form/inscription-form.component';
import { FicheInscriptionComponent } from './fiche/fiche-inscription.component';
import { InscriptionsAValiderComponent } from './a-valider/a-valider.component';
import { PreinscriptionsComponent } from './preinscriptions/preinscriptions.component';
import { InscriptionSansInternetComponent } from './sans-internet/inscription-sans-internet.component';
import { ReglagesInscriptionComponent } from './reglages/reglages-inscription.component';

const BUREAU = { canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR, Role.SECRETARIAT], droits: ['INSCRIRE'] } };

export const INSCRIPTIONS_ROUTE: Route[] = [
  { path: '', component: InscriptionListComponent },
  { path: 'nouveau', component: InscriptionFormComponent },
  { path: 'sans-internet', component: InscriptionSansInternetComponent, ...BUREAU },
  { path: 'a-valider', component: InscriptionsAValiderComponent, ...BUREAU },
  { path: 'preinscriptions', component: PreinscriptionsComponent, ...BUREAU },
  { path: 'reglages', component: ReglagesInscriptionComponent, canActivate: [RoleGuard], data: { roles: [Role.ADMINISTRATEUR] } },
  { path: 'fiche/:id', component: FicheInscriptionComponent },
];
