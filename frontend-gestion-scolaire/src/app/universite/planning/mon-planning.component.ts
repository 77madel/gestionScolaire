import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AuthService, Role } from '@core';
import { aujourdHui, decaler } from '../bornes-dates';
import { executer } from '../confirmation';
import { GrilleSemaineComponent } from './grille-semaine.component';
import { NavigationSemaineComponent } from './navigation-semaine.component';
import { PlanningDto, STATUTS_SEANCE, SeanceDto, groupesDe, heure } from './planning.model';
import { PlanningService } from './planning.service';
import { lundiDe } from './semaine';

/** Emploi du temps publié de l'étudiant ou de l'enseignant connecté. */
@Component({
  selector: 'app-mon-planning',
  imports: [DatePipe, RouterLink, FeatherModule, GrilleSemaineComponent, NavigationSemaineComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Emploi du temps</h5></li></ul>
      <div class="section-body">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
          <app-navigation-semaine [lundi]="lundi" (lundiChange)="changer($event)"></app-navigation-semaine>
          <div class="d-flex flex-wrap gap-2 ms-auto">
            <button type="button" class="btn-pill btn-pill--contour" [disabled]="!planning?.seances?.length" (click)="telecharger('pdf')">
              <i-feather name="printer" class="icon-16"></i-feather> PDF de la semaine</button>
            <button type="button" class="btn-pill btn-pill--contour" title="Fichier à ouvrir avec l'agenda du téléphone ou de l'ordinateur" (click)="telecharger('calendrier')">
              <i-feather name="calendar" class="icon-16"></i-feather> Mettre dans mon agenda</button>
          </div>
        </div>
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (choisie; as s) {
          <div class="carte-arrondie mb-3">
            <div class="carte-arrondie__entete flex-wrap">
              <h6 class="mb-0">{{ s.ecIntitule }} <span [class]="statuts[s.statut].badge">{{ statuts[s.statut].libelle }}</span></h6>
              <button type="button" class="btn-icone" title="Fermer" (click)="choisie = null"><i-feather name="x" class="icon-16"></i-feather></button>
            </div>
            <p class="mb-0">{{ s.debut | date: 'dd/MM/yyyy' }}, de {{ heure(s.debut) }} à {{ heure(s.fin) }}, {{ s.salle }}. {{ groupes(s) }}, {{ s.enseignant }}.
              @if (s.motif) { <br>Motif : {{ s.motif }} }
              @if (s.rattrapeeLe) { <br>Rattrapée le {{ s.rattrapeeLe | date: "dd/MM/yyyy 'à' HH:mm" }}. }
              @if (s.rattrape) { <br>Rattrapage de la séance du {{ s.rattrape | date: 'dd/MM/yyyy' }}. }</p>
            @if (enseignant && tenue(s)) {
              <div class="d-flex flex-wrap gap-2 mt-3">
                <a class="btn-pill" [class.btn-pill--plein]="!terminee(s)" [class.btn-pill--contour]="terminee(s)" [routerLink]="['/ecole/appel', s.id]"><i-feather name="check-square" class="icon-16"></i-feather> {{ terminee(s) ? "Voir l'appel" : "Faire l'appel" }}</a>
                @if (s.statut === 'PLANIFIEE' && terminee(s)) { <button type="button" class="btn-pill btn-pill--contour" (click)="declarer(s)">J'ai fait cette séance</button> }
              </div>
            }
          </div>
        }
        <div class="carte-arrondie">
          @if (planning; as p) {
            @if (!p.seances.length) { <p class="text-muted">Aucune séance publiée cette semaine.</p> }
            <app-grille-semaine [lundi]="lundi" [seances]="p.seances" [joursFeries]="p.joursFeries" [choisie]="choisie?.id ?? null" (choisir)="choisie = $event"></app-grille-semaine>
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class MonPlanningComponent implements OnInit {
  lundi = lundiDe(aujourdHui());
  planning: PlanningDto | null = null;
  choisie: SeanceDto | null = null;
  erreur = '';
  readonly enseignant: boolean;
  readonly statuts = STATUTS_SEANCE;
  readonly heure = heure;
  readonly groupes = groupesDe;

  constructor(private service: PlanningService, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    this.charger();
  }

  changer(lundi: string): void {
    this.lundi = lundi;
    this.choisie = null;
    this.charger();
  }

  terminee(seance: SeanceDto): boolean {
    return new Date(seance.fin) <= new Date();
  }

  /** Commencée ou presque, ni reportée ni annulée : l'appel est ouvert. */
  tenue(seance: SeanceDto): boolean {
    return ['PLANIFIEE', 'FAITE'].includes(seance.statut) && new Date(seance.debut).getTime() - 15 * 60_000 <= Date.now();
  }

  declarer(seance: SeanceDto): void {
    executer(this.service.declarer(seance.id, true), (s) => {
      this.choisie = s;
      this.charger();
    });
  }

  /** L'agenda reçoit les six prochains mois. */
  telecharger(document: 'pdf' | 'calendrier'): void {
    this.service.telechargerMien(document, this.lundi, decaler(this.lundi, document === 'pdf' ? { jours: 6 } : { mois: 6 }));
  }

  private charger(): void {
    this.service.monPlanning(this.lundi, decaler(this.lundi, { jours: 6 })).subscribe({
      next: (p) => (this.planning = p),
      error: (e: Error) => (this.erreur = e.message),
    });
  }
}
