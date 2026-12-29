import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { AnneeDto } from '../scolarite.model';
import { StatistiqueDto } from './statistiques.model';
import { StatistiquesService } from './statistiques.service';
import { TableauStatistiqueComponent } from './tableau-statistique.component';

/** Un état de la tutelle, calculé pour l'année choisie. */
@Component({
  selector: 'app-etat-tutelle-detail',
  imports: [RouterLink, FeatherModule, ChoixAnneeComponent, TableauStatistiqueComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">{{ etat?.titre ?? 'État statistique' }}</h5></li>
        <li class="breadcrumb-item"><a routerLink="/universite/statistiques/etats">États de la tutelle</a></li>
      </ul>
      <div class="section-body">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
          <app-choix-annee (annee)="changerAnnee($event)"></app-choix-annee>
          @if (etat && annee) {
            <div class="d-flex gap-2 ms-auto">
              <button type="button" class="btn-export btn-export--pdf" (click)="service.exporterEtat(id, annee.id, false)"><i-feather name="download" class="icon-16"></i-feather> PDF</button>
              <button type="button" class="btn-export btn-export--excel" (click)="service.exporterEtat(id, annee.id, true)"><i-feather name="download" class="icon-16"></i-feather> Excel</button>
            </div>
          }
        </div>
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (etat; as e) {
          @if (e.entete) { <p style="white-space: pre-line">{{ e.entete }}</p> }
          @for (t of e.tableaux; track t.titre) { <app-tableau-statistique [tableau]="t"></app-tableau-statistique> }
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class EtatTutelleDetailComponent implements OnInit {
  id = '';
  annee: AnneeDto | null = null;
  etat: StatistiqueDto | null = null;
  erreur = '';

  private readonly destroyRef = inject(DestroyRef);

  constructor(readonly service: StatistiquesService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((p) => {
      this.id = p.get('id') as string;
      this.charger();
    });
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.charger();
  }

  private charger(): void {
    if (!this.annee) return;
    this.erreur = '';
    this.etat = null;
    this.service.etat(this.id, this.annee.id).subscribe({ next: (e) => (this.etat = e), error: (e: Error) => (this.erreur = e.message) });
  }
}
