import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

/** Titre et pages de la protection des données. */
@Component({
  selector: 'app-onglets-donnees',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <ul class="breadcrumb breadcrumb-style">
      <li class="breadcrumb-item"><h5 class="page-title m-b-0">Protection des données</h5></li>
      <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
    </ul>
    <div class="onglet-segmente flex-wrap mb-3">
      <a class="onglet-segmente__bouton" routerLink="/ecole/donnees" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">Demandes des familles</a>
      <a class="onglet-segmente__bouton" routerLink="/ecole/donnees/durees" routerLinkActive="onglet-segmente__bouton--actif">Durées</a>
      <a class="onglet-segmente__bouton" routerLink="/ecole/donnees/information" routerLinkActive="onglet-segmente__bouton--actif">Page des familles</a>
      <a class="onglet-segmente__bouton" routerLink="/ecole/donnees/incidents" routerLinkActive="onglet-segmente__bouton--actif">Fuites de données</a>
    </div>`,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsDonneesComponent {}
