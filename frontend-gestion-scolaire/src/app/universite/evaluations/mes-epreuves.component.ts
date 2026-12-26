import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { aujourdHui } from '../bornes-dates';
import { ExamensService } from '../examens/examens.service';
import { MonEpreuveDto, TYPES_EPREUVE } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Épreuves de l'étudiant connecté. Aucune note : les résultats sont communiqués après la signature du PV (RG-EVA-11). */
@Component({
  selector: 'app-mes-epreuves',
  imports: [DatePipe, FeatherModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Évaluations</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="alert alert-info">Tes résultats seront communiqués après la décision du jury.</div>
        @for (bloc of blocs; track bloc.titre) {
          <div class="carte-arrondie mb-3">
            <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0">{{ bloc.titre }}</h6>
              @if (bloc.convocation) { <button type="button" class="btn-pill btn-pill--contour ms-auto" (click)="examens.telechargerMaConvocation()"><i-feather name="download" class="icon-16"></i-feather> Ma convocation</button> }</div>
            <ul class="liste-taches">
              @for (e of bloc.epreuves; track $index) {
                <li><span><strong>{{ e.cours }}</strong><br><small class="text-muted">{{ e.intitule }}@if (e.intitule !== types[e.type]) { ({{ types[e.type] }})}@if (e.part) {, {{ e.part }} % de la note du cours}</small>
                  @if (e.salle) { <br>{{ e.salle }}, place {{ e.place }} }</span>
                  <span class="text-nowrap">{{ e.date | date: 'EEE d MMMM' }}@if (e.debut) { <br>de {{ e.debut | date: 'HH:mm' }} à {{ e.fin | date: 'HH:mm' }} }</span></li>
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

  constructor(private service: EvaluationsService, readonly examens: ExamensService) {}

  get blocs(): { titre: string; vide: string; convocation: boolean; epreuves: MonEpreuveDto[] }[] {
    const jour = aujourdHui();
    const toutes = this.epreuves ?? [];
    const aVenir = toutes.filter((e) => e.date >= jour);
    return [
      { titre: 'À venir', vide: "Aucune épreuve annoncée pour l'instant.", convocation: aVenir.some((e) => e.salle), epreuves: aVenir },
      { titre: 'Passées', vide: 'Aucune épreuve passée.', convocation: false, epreuves: toutes.filter((e) => e.date < jour).reverse() },
    ];
  }

  ngOnInit(): void {
    this.service.mesEpreuves().subscribe({ next: (e) => (this.epreuves = e), error: (e: Error) => (this.erreur = e.message) });
  }
}
