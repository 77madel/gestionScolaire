import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ExamensEcoleService, MesExamensDto } from '@core';
import { SaisieCopiesComponent } from './saisie-copies.component';

/** Pour l'enseignant : les salles à surveiller et les copies à corriger. */
@Component({
  selector: 'app-mes-examens',
  imports: [DatePipe, RouterLink, SaisieCopiesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Mes examens</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/espace-enseignant/tableau-de-bord"><i class="fas fa-home font-17"></i></a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (epreuve) { <app-saisie-copies [epreuve]="epreuve" [enseignant]="true" (fermer)="epreuve = ''; charger()" /> }
        @else if (d) {
          <div class="carte-arrondie mb-3">
            <h6>Copies à corriger</h6>
            @for (c of d.corrections; track c.epreuveId) {
              <div class="d-flex flex-wrap align-items-center gap-2 border-top py-3">
                <div class="me-auto"><strong>{{ c.matiere }}</strong>, {{ c.session }}<small class="d-block text-muted">Épreuve du {{ c.jour | date: 'dd/MM/yyyy' }}, {{ c.notees }} note(s) sur {{ c.copies }}</small></div>
                @if (c.rendueLe) { <span class="badge-statut badge-statut--vert">Rendues</span> }
                <button type="button" class="btn-pill" [class.btn-pill--plein]="!c.rendueLe" [class.btn-pill--contour]="c.rendueLe" (click)="epreuve = c.epreuveId">{{ c.rendueLe ? 'Voir' : 'Corriger' }}</button>
              </div>
            } @empty { <p class="text-muted mb-0">Aucune copie pour le moment.</p> }
          </div>
          <div class="carte-arrondie">
            <h6>Mes surveillances</h6>
            @for (s of d.surveillances; track $index) {
              <div class="border-top py-3"><strong>{{ s.jour | date: 'EEEE d MMMM' }}, {{ s.heureDebut.slice(0, 5) }} à {{ s.heureFin.slice(0, 5) }}</strong>, {{ s.salle }}<small class="d-block text-muted">{{ s.matiere }}, {{ s.session }}</small></div>
            } @empty { <p class="text-muted mb-0">Aucune surveillance prévue.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class MesExamensComponent implements OnInit {
  d: MesExamensDto | null = null;
  epreuve = '';
  erreur = '';

  constructor(private service: ExamensEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.mesExamens().subscribe({ next: (d) => (this.d = d), error: (e: Error) => (this.erreur = e.message) });
  }
}
