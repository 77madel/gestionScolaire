import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { SurveillanceDto } from './examens.model';
import { ExamensService } from './examens.service';

/** Surveillances à venir de l'enseignant connecté ; rien ne s'affiche s'il n'en a pas. */
@Component({
  selector: 'app-surveillances',
  imports: [DatePipe, FeatherModule],
  template: `
    @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
    @if (surveillances.length) {
      <div class="carte-arrondie mb-3">
        <h6>Mes surveillances</h6>
        <ul class="liste-taches">
          @for (s of surveillances; track s.evaluationId) {
            <li><span><strong>{{ s.debut | date: 'EEEE d MMMM' }}, de {{ s.debut | date: 'HH:mm' }} à {{ s.fin | date: 'HH:mm' }}</strong><br>
              <small class="text-muted">{{ s.cours }}, {{ s.salle }}, {{ s.etudiants }} étudiant{{ s.etudiants > 1 ? 's' : '' }}@if (s.collegues.length) {, avec {{ s.collegues.join(', ') }}}</small></span>
              <button type="button" class="btn-pill btn-pill--contour" (click)="emargement(s)"><i-feather name="printer" class="icon-16"></i-feather> Émargement</button></li>
          }
        </ul>
      </div>
    }
  `,
  styleUrls: ['../universite.scss'],
})
export class SurveillancesComponent implements OnInit {
  surveillances: SurveillanceDto[] = [];
  erreur = '';

  constructor(private service: ExamensService) {}

  ngOnInit(): void {
    this.service.mesSurveillances().subscribe({ next: (s) => (this.surveillances = s), error: (e: Error) => (this.erreur = e.message) });
  }

  emargement(s: SurveillanceDto): void {
    this.service.telechargerEmargement(s.evaluationId, `${s.salle}-${s.debut.slice(0, 10)}`, s.salleId);
  }
}
