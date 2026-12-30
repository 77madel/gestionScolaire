import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { SiDroitEcoleDirective } from '@core';

/** Titre et pages de la vie scolaire. */
@Component({
  selector: 'app-onglets-vie-scolaire',
  imports: [RouterLink, RouterLinkActive, SiDroitEcoleDirective],
  template: `
    <ul class="breadcrumb breadcrumb-style">
      <li class="breadcrumb-item"><h5 class="page-title m-b-0">Vie scolaire</h5></li>
      <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
    </ul>
    <div class="onglet-segmente flex-wrap mb-3">
      <a *siDroitEcole="'DISCIPLINE_VOIR'" class="onglet-segmente__bouton" routerLink="/ecole/vie-scolaire" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">Incidents et félicitations</a>
      <a *siDroitEcole="'DISCIPLINE_VOIR'" class="onglet-segmente__bouton" routerLink="/ecole/vie-scolaire/conseil" routerLinkActive="onglet-segmente__bouton--actif">Conseil de discipline</a>
      <a *siDroitEcole="'BILLETS'" class="onglet-segmente__bouton" routerLink="/ecole/vie-scolaire/entrees" routerLinkActive="onglet-segmente__bouton--actif">Entrées</a>
      <a *siDroitEcole="'BILLETS'" class="onglet-segmente__bouton" routerLink="/ecole/vie-scolaire/billets" routerLinkActive="onglet-segmente__bouton--actif">Billets</a>
      <a *siDroitEcole="'MANUELS'" class="onglet-segmente__bouton" routerLink="/ecole/vie-scolaire/manuels" routerLinkActive="onglet-segmente__bouton--actif">Manuels</a>
      <a *siDroitEcole="'DIRECTION'" class="onglet-segmente__bouton" routerLink="/ecole/vie-scolaire/reglages" routerLinkActive="onglet-segmente__bouton--actif">Réglages</a>
    </div>`,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsVieScolaireComponent {}
