import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { FORMULAIRE } from '../formulaire';
import { executer } from '../confirmation';
import { JOURS_SEMAINE } from '../planning/planning.model';
import { ScolariteService } from '../scolarite.service';
import { ReglageStatistiqueDto } from './statistiques.model';
import { StatistiquesService } from './statistiques.service';

/** Jours et heures d'ouverture des salles : ils fixent ce que veut dire une salle occupée à 100 %. */
@Component({
  selector: 'app-reglage-statistiques',
  imports: [FORMULAIRE, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Heures d'ouverture des salles</h5></li>
        <li class="breadcrumb-item"><a routerLink="/universite/statistiques" [queryParams]="{ domaine: 'SALLES' }">Statistiques</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (reglage; as r) {
          <form #f="ngForm" class="carte-arrondie" (ngSubmit)="enregistrer()" [manque]="!r.jours.length && 'Choisissez au moins un jour.'">
            <p class="text-muted">Le taux d'occupation compare les heures où une salle est prise aux heures où elle est ouverte.</p>
            <fieldset [disabled]="!scolarite.estDirection">
              <div class="row">
                <div class="col-md-4 mb-2"><label class="form-label mb-0" for="ouverture">Ouverture *</label><input id="ouverture" name="ouverture" type="time" class="form-control" [(ngModel)]="r.ouverture" required></div>
                <div class="col-md-4 mb-2"><label class="form-label mb-0" for="fermeture">Fermeture *</label><input id="fermeture" name="fermeture" type="time" class="form-control" [(ngModel)]="r.fermeture" required></div>
                <div class="col-md-4 mb-2"><label class="form-label mb-0" for="creneau">Durée d'un créneau (minutes) *</label><input id="creneau" name="creneau" type="number" class="form-control" [(ngModel)]="r.creneau" required min="30" max="480" step="1"></div>
              </div>
              <p class="mb-1">Jours d'ouverture *</p>
              <div class="d-flex flex-wrap gap-3 mb-3">
                @for (j of jours; track j) { <label class="mb-0"><input type="checkbox" class="form-check-input me-1" [checked]="r.jours.includes($index + 1)" (change)="basculer(r, $index + 1)"> {{ j }}</label> }
              </div>
            </fieldset>
            @if (scolarite.estDirection) { <button type="submit" class="btn btn-primary" [disabled]="envoi">Enregistrer</button> }
            @else { <p class="text-muted mb-0">Seule la direction change ces heures.</p> }
          </form>
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class ReglageStatistiquesComponent implements OnInit {
  reglage: ReglageStatistiqueDto | null = null;
  envoi = false;
  erreur = '';
  readonly jours = JOURS_SEMAINE;

  constructor(private service: StatistiquesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  basculer(r: ReglageStatistiqueDto, jour: number): void {
    r.jours = r.jours.includes(jour) ? r.jours.filter((j) => j !== jour) : [...r.jours, jour];
  }

  enregistrer(): void {
    this.envoi = true;
    executer(this.service.regler(this.reglage!).pipe(finalize(() => (this.envoi = false))), (r) => {
      this.reglage = r;
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false });
    });
  }
}
