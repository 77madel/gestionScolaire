import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { SiDroitEcoleDirective } from '@core';

/** Titre et pages des statistiques ; un enseignant n'a que les résultats de ses classes. */
@Component({
  selector: 'app-onglets-statistiques',
  imports: [RouterLink, RouterLinkActive, SiDroitEcoleDirective],
  template: `
    <ul class="breadcrumb breadcrumb-style">
      <li class="breadcrumb-item"><h5 class="page-title m-b-0">Statistiques</h5></li>
      <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
    </ul>
    <div *siDroitEcole="'STATISTIQUES'" class="onglet-segmente flex-wrap mb-3">
      <a class="onglet-segmente__bouton" routerLink="/ecole/statistiques" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">Résultats</a>
      <a class="onglet-segmente__bouton" routerLink="/ecole/statistiques/annees" routerLinkActive="onglet-segmente__bouton--actif">D'une année à l'autre</a>
      <a class="onglet-segmente__bouton" routerLink="/ecole/statistiques/etats" routerLinkActive="onglet-segmente__bouton--actif">États CAP et académie</a>
      <a *siDroitEcole="'DIRECTION'" class="onglet-segmente__bouton" routerLink="/ecole/statistiques/reglages" routerLinkActive="onglet-segmente__bouton--actif">Réglages</a>
    </div>`,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsStatistiquesComponent {}
