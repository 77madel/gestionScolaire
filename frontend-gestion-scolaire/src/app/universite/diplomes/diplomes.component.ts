import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CandidatsComponent } from './candidats.component';
import { ModelesDiplomeComponent } from './modeles-diplome.component';
import { RegistreComponent } from './registre.component';

/** Attestations de réussite, diplômes et suppléments : dossiers, registre, règles et modèles. */
@Component({
  selector: 'app-diplomes',
  imports: [RouterLink, CandidatsComponent, RegistreComponent, ModelesDiplomeComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Attestations et diplômes</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Évaluations</li>
      </ul>
      <div class="section-body">
        <div class="onglet-segmente mb-3">
          @for (o of onglets; track o.id) {
            <button type="button" class="onglet-segmente__bouton" [class.onglet-segmente__bouton--actif]="onglet === o.id" (click)="onglet = o.id">{{ o.titre }}</button>
          }
        </div>
        @switch (onglet) {
          @case ('dossiers') { <app-candidats (modeles)="onglet = 'modeles'"></app-candidats> }
          @case ('registre') { <app-registre></app-registre> }
          @case ('modeles') { <app-modeles-diplome></app-modeles-diplome> }
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class DiplomesComponent {
  onglet: 'dossiers' | 'registre' | 'modeles' = 'dossiers';
  readonly onglets = [
    { id: 'dossiers', titre: 'Dossiers' },
    { id: 'registre', titre: 'Registre' },
    { id: 'modeles', titre: 'Règles et modèles' },
  ] as const;
}
