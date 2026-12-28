import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SanctionsDossierComponent } from './sanctions-dossier.component';

/** Toutes les sanctions de l'université ; une nouvelle se saisit dans le dossier de l'étudiant. */
@Component({
  selector: 'app-sanctions',
  imports: [RouterLink, SanctionsDossierComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Sanctions</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Étudiants</li>
      </ul>
      <div class="section-body">
        <div class="alert alert-info">Pour ajouter une sanction, ouvrez le dossier de l'étudiant depuis <a class="alert-link" routerLink="/universite/etudiants">la liste des étudiants</a>, puis « Sanctions ».</div>
        <app-sanctions-dossier></app-sanctions-dossier>
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class SanctionsComponent {}
