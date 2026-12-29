import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AbsencesEcoleService, CoursAppelDto, JourneeDto, SiDroitEcoleDirective, StatutJustification, aujourdhui, heure, resumeAppel } from '@core';
import { OngletsAbsencesComponent } from './onglets-absences.component';

/** Les appels et les absents d'un jour, pour toute l'école. */
@Component({
  selector: 'app-journee-absences',
  imports: [DatePipe, FormsModule, RouterLink, OngletsAbsencesComponent, SiDroitEcoleDirective],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Absences</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Absences du jour</li>
        <li *siDroitEcole="'ABSENCES_GERER'" class="breadcrumb-item ms-auto"><a routerLink="/ecole/absences/nouveau" class="btn-pill btn-pill--plein">Signaler une absence</a></li>
      </ul>
      <div class="section-body">
        <app-onglets-absences />
        <div class="d-flex flex-wrap align-items-end gap-3 mb-3">
          <div><label class="form-label" for="jour">Jour</label><input id="jour" type="date" class="form-control champ-arrondi" [(ngModel)]="date" [max]="max" (ngModelChange)="charger()"></div>
          @if (jour?.messagesEnAttente; as n) { <p class="text-muted mb-2">{{ n }} message{{ n > 1 ? 's' : '' }} aux familles {{ n > 1 ? 'vont' : 'va' }} partir. Corriger un appel avant l'envoi annule son message.</p> }
        </div>
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (jour; as j) {
          @if (j.ferme) { <div class="alert alert-info">Pas de cours ce jour : {{ j.ferme }}.</div> }
          <div class="row">
            <div class="col-lg-7 mb-3"><div class="carte-arrondie">
              <h6>Élèves absents ou en retard <span class="pastille-compte">{{ j.absents.length }}</span></h6>
              @for (a of j.absents; track a.eleveId) {
                <div class="py-2 border-bottom d-flex flex-wrap justify-content-between gap-2">
                  <div><a [routerLink]="['/ecole/absences/eleve']" [queryParams]="{ eleve: a.eleveId }"><strong>{{ a.eleve }}</strong></a> {{ a.classe }}<small class="d-block text-muted">{{ a.detail }}</small></div>
                  <div>
                    @if (a.statut === Statut.JUSTIFIE) { <span class="badge-statut badge-statut--vert">Justifié</span> }
                    @else if (a.statut === Statut.EN_ATTENTE) { <span class="badge-statut badge-statut--orange">Justificatif à voir</span> }
                    @else { <span class="badge-statut badge-statut--rouge">Non justifié</span> }
                  </div>
                </div>
              } @empty { <p class="text-muted mb-0">Aucun absent noté.</p> }
            </div></div>
            <div class="col-lg-5 mb-3"><div class="carte-arrondie">
              <h6>Appels faits <span class="pastille-compte">{{ faits(j.cours) }} sur {{ j.cours.length }}</span></h6>
              @for (c of j.cours; track $index) {
                <div class="py-2 border-bottom d-flex flex-wrap justify-content-between gap-2">
                  <div>{{ court(c.debut) }} <strong>{{ c.classe }}</strong>, {{ c.matiere }}<small class="d-block text-muted">{{ c.enseignant }}</small></div>
                  <div>
                    @if (c.appel) { <span class="badge-statut badge-statut--vert">{{ resume(c.appel.marques) }}</span> <small class="d-block text-muted">à {{ c.appel.faitLe | date: 'HH:mm' }}</small> }
                    @else if (commence(c)) { <span class="badge-statut badge-statut--orange">Pas fait</span> }
                    @else { <span class="badge-statut badge-statut--gris">À venir</span> }
                  </div>
                </div>
              } @empty { <p class="text-muted mb-0">Aucun cours ce jour.</p> }
            </div></div>
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class JourneeAbsencesComponent implements OnInit {
  readonly Statut = StatutJustification;
  readonly court = heure;
  readonly resume = resumeAppel;
  readonly max = aujourdhui();
  date = aujourdhui();
  jour: JourneeDto | null = null;
  erreur = '';

  constructor(private service: AbsencesEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    const demande = this.date;
    if (!demande) return;
    this.erreur = '';
    this.service.journee(demande).subscribe({
      next: (j) => { if (demande === this.date) this.jour = j; },
      error: (e: Error) => { this.jour = null; this.erreur = e.message; },
    });
  }

  faits(cours: CoursAppelDto[]): number {
    return cours.filter((c) => c.appel).length;
  }

  commence(c: CoursAppelDto): boolean {
    return new Date(`${c.date}T${c.debut}`) <= new Date();
  }
}
