import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { aujourdHui } from '../bornes-dates';
import { MonEpreuveDto, TYPES_EPREUVE } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Épreuves de l'étudiant connecté. Aucune note : les résultats sont communiqués après la signature du PV (RG-EVA-11). */
@Component({
  selector: 'app-mes-epreuves',
  imports: [DatePipe],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Évaluations</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="alert alert-info">Tes résultats seront communiqués après la décision du jury.</div>
        @for (bloc of blocs; track bloc.titre) {
          <div class="carte-arrondie mb-3">
            <h6>{{ bloc.titre }}</h6>
            <ul class="liste-taches">
              @for (e of bloc.epreuves; track $index) {
                <li><span><strong>{{ e.cours }}</strong><br><small class="text-muted">{{ e.intitule }}@if (e.intitule !== types[e.type]) { ({{ types[e.type] }})}@if (e.part) {, {{ e.part }} % de la note du cours}</small></span>
                  <span class="text-nowrap">{{ e.date | date: 'EEE d MMMM' }}</span></li>
              } @empty { <li class="text-muted">{{ epreuves ? bloc.vide : 'Chargement…' }}</li> }
            </ul>
          </div>
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class MesEpreuvesComponent implements OnInit {
  epreuves: MonEpreuveDto[] | null = null;
  erreur = '';
  readonly types = TYPES_EPREUVE;

  constructor(private service: EvaluationsService) {}

  get blocs(): { titre: string; vide: string; epreuves: MonEpreuveDto[] }[] {
    const jour = aujourdHui();
    const toutes = this.epreuves ?? [];
    return [
      { titre: 'À venir', vide: "Aucune épreuve annoncée pour l'instant.", epreuves: toutes.filter((e) => e.date >= jour) },
      { titre: 'Passées', vide: 'Aucune épreuve passée.', epreuves: toutes.filter((e) => e.date < jour).reverse() },
    ];
  }

  ngOnInit(): void {
    this.service.mesEpreuves().subscribe({ next: (e) => (this.epreuves = e), error: (e: Error) => (this.erreur = e.message) });
  }
}
