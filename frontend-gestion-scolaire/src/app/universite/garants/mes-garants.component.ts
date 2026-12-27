import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import { LIBELLES_LIEN_GARANT } from '../scolarite.model';
import { MonGarantDto, PARTS } from './garants.model';
import { GarantsService } from './garants.service';

/** L'étudiant majeur choisit ce que son garant voit de son dossier. */
@Component({
  selector: 'app-mes-garants',
  imports: [DatePipe, FormsModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Mon garant</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @for (g of garants; track g.id) {
          <form class="carte-arrondie mb-3" (ngSubmit)="enregistrer(g)">
            <h6 class="mb-1">{{ g.garant }}</h6>
            <p class="text-muted">{{ liens[g.lien] }}@if (g.telephone) {, {{ g.telephone }}}</p>
            @if (g.majeurLe) {
              <p class="mb-0">Avant ta majorité, le {{ g.majeurLe | date: 'dd/MM/yyyy' }}, ton garant voit tes résultats, tes paiements et tes absences. Ensuite, c'est toi qui choisis.</p>
            } @else {
              <p>Coche ce que tu acceptes de lui montrer. Tu peux changer d'avis à tout moment.</p>
              <div class="mb-3">@for (p of parts; track p.code) { <label class="me-3"><input type="checkbox" class="form-check-input me-1" [name]="p.code + g.id" [(ngModel)]="g.accord[p.code]"> {{ p.libelle }}</label> }</div>
              <button type="submit" class="btn btn-primary" [disabled]="envoi">Enregistrer</button>
            }
          </form>
        } @empty {
          @if (garants) { <div class="carte-arrondie text-muted">Aucun garant n'a de compte pour suivre ton dossier. La scolarité peut en créer un à ta demande.</div> }
          @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class MesGarantsComponent implements OnInit {
  garants: MonGarantDto[] | null = null;
  envoi = false;
  erreur = '';
  readonly parts = PARTS;
  readonly liens = LIBELLES_LIEN_GARANT;

  constructor(private service: GarantsService) {}

  ngOnInit(): void {
    this.service.miens().subscribe({ next: (g) => (this.garants = g), error: (e: Error) => (this.erreur = e.message) });
  }

  enregistrer(garant: MonGarantDto): void {
    this.envoi = true;
    executer(this.service.autoriser(garant.id, garant.accord).pipe(finalize(() => (this.envoi = false))), () =>
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1500, showConfirmButton: false })
    );
  }
}
