import { Route } from '@angular/router';
import { Page404Component } from '../authentication/page404/page404.component';
import { TableauDeBordUniversiteComponent } from './tableau-de-bord/tableau-de-bord-universite.component';
import { StructureComponent } from './structure/structure.component';
import { FormationsComponent } from './formations/formations.component';
import { MaquetteListComponent } from './maquettes/maquette-list.component';
import { MaquetteDetailComponent } from './maquettes/maquette-detail.component';

/** /dashboard d'une université : mêmes adresses que l'école, pour que tous les liens « accueil » y mènent. */
export const TABLEAU_DE_BORD_UNIVERSITE_ROUTE: Route[] = [
  { path: '', redirectTo: 'main', pathMatch: 'full' },
  { path: 'main', component: TableauDeBordUniversiteComponent },
  { path: '**', component: Page404Component },
];

export const UNIVERSITE_ROUTE: Route[] = [
  { path: '', redirectTo: '/dashboard/main', pathMatch: 'full' },
  { path: 'structure', component: StructureComponent },
  { path: 'formations', component: FormationsComponent },
  { path: 'maquettes', component: MaquetteListComponent },
  { path: 'maquettes/:id', component: MaquetteDetailComponent },
  { path: '**', component: Page404Component },
];
