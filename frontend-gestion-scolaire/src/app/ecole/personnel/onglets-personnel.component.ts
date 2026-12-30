import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { SiDroitEcoleDirective } from '@core';

/** Titre et pages du suivi des enseignants. */
@Component({
  selector: 'app-onglets-personnel',
  imports: [RouterLink, RouterLinkActive, SiDroitEcoleDirective],
  template: `
    <ul class="breadcrumb breadcrumb-style">
      <li class="breadcrumb-item"><h5 class="page-title m-b-0">Heures et absences</h5></li>
      <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
    </ul>
    <div class="onglet-segmente flex-wrap mb-3">
      <a *siDroitEcole="'HEURES_VOIR'" class="onglet-segmente__bouton" routerLink="/ecole/personnel" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">Heures du mois</a>
      <a *siDroitEcole="'ENSEIGNANTS_ABSENCES'" class="onglet-segmente__bouton" routerLink="/ecole/personnel/absences" routerLinkActive="onglet-segmente__bouton--actif">Absences</a>
      <a *siDroitEcole="'ENSEIGNANTS_GERER'" class="onglet-segmente__bouton" routerLink="/ecole/personnel/echeances" routerLinkActive="onglet-segmente__bouton--actif">Contrats à renouveler</a>
    </div>`,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsPersonnelComponent {}
