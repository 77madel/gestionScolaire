import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { ScolariteService } from '../scolarite.service';
import { ChampsReglesComponent } from './champs-regles.component';
import { ReglageEvaluationDto } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Règles de calcul de l'université : la direction les fixe, le personnel les lit. */
@Component({
  selector: 'app-reglage-evaluation',
  imports: [FormsModule, RouterLink, ChampsReglesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Règles d'évaluation</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Évaluations</li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (reglage; as r) {
          <div class="carte-arrondie">
            <p>Ces règles sont celles de votre université. Chaque nouvelle maquette les reprend, et une formation peut ensuite avoir les siennes.
              Les maquettes déjà créées gardent leurs règles : elles se changent depuis <a routerLink="/universite/maquettes">leur page</a>.</p>
            @if (!scolarite.estDirection) { <p class="text-muted">Seule la direction peut les modifier.</p> }
            <form #f="ngForm" (ngSubmit)="enregistrer()">
              <fieldset [disabled]="!scolarite.estDirection">
                <app-champs-regles [regles]="r.regles"></app-champs-regles>
                <h6>Saisie des notes</h6>
                <div class="row">
                  <div class="col-md-6 mb-3"><label class="form-label" for="qui">Qui saisit les notes</label>
                    <select id="qui" name="qui" class="form-select" [(ngModel)]="r.saisieParPersonnel">
                      <option [ngValue]="false">Seulement l'enseignant du cours</option>
                      <option [ngValue]="true">L'enseignant, ou la scolarité et la direction à sa place</option></select></div>
                  <div class="col-md-6 mb-3"><label class="form-label" for="delai">Délai pour saisir après une épreuve (jours) *</label>
                    <input id="delai" name="delai" type="number" class="form-control" [(ngModel)]="r.delaiSaisieJours" required min="1" max="120" step="1">
                    <small class="text-muted">Ensuite, le cours est signalé en retard.</small></div>
                  <div class="col-md-6 mb-3"><label class="form-label" for="ecart">Écart signalé entre deux correcteurs (points sur 20) *</label>
                    <input id="ecart" name="ecart" type="number" class="form-control" [(ngModel)]="r.ecartCorrecteurs" required min="0" max="20" step="0.25">
                    <small class="text-muted">Quand une épreuve est corrigée deux fois.</small></div>
                </div>
              </fieldset>
              @if (scolarite.estDirection) { <button type="submit" class="btn btn-primary" [disabled]="f.invalid || envoi">Enregistrer</button> }
            </form>
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class ReglageEvaluationComponent implements OnInit {
  reglage: ReglageEvaluationDto | null = null;
  envoi = false;
  erreur = '';

  constructor(private service: EvaluationsService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.service.reglage().subscribe({ next: (r) => (this.reglage = r), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(): void {
    if (!this.reglage) return;
    this.envoi = true;
    this.service.regler(this.reglage).pipe(finalize(() => (this.envoi = false))).subscribe({
      next: (r) => {
        this.reglage = r;
        Swal.fire({ icon: 'success', title: 'Règles enregistrées', timer: 1500, showConfirmButton: false });
      },
      error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Action impossible', text: e.message }),
    });
  }
}
