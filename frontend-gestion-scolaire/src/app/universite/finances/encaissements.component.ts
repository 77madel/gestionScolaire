import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Subscription } from 'rxjs';
import { aujourdHui } from '../bornes-dates';
import { EncaissementsDto, LIBELLES_MODE } from './finances.model';
import { FinancesService } from './finances.service';

/** Totaux encaissés sur une période et écritures pour le logiciel de comptabilité (EF-FIN-12). */
@Component({
  selector: 'app-encaissements',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Export comptable</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Finances</li>
      </ul>
      <div class="section-body">
        <div class="carte-arrondie">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
            Du <input type="date" class="form-control w-auto" [(ngModel)]="debut" (ngModelChange)="charger()" [max]="fin" aria-label="Du">
            au <input type="date" class="form-control w-auto" [(ngModel)]="fin" (ngModelChange)="charger()" [min]="debut" [max]="jour" aria-label="Au">
          </div>
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @if (donnees; as d) {
            <div class="text-muted">Encaissé, annulations déduites</div>
            <div class="h4">{{ d.encaisse | number }} FCFA</div>
            <ul class="liste-taches mb-3">
              @for (t of d.totaux; track t.mode) { <li><span>{{ modes[t.mode] }} <small class="text-muted">({{ t.nombre }} opération{{ t.nombre > 1 ? 's' : '' }})</small></span><strong>{{ t.montant | number }} FCFA</strong></li> }
              @empty { <li class="text-muted">Aucun encaissement sur cette période.</li> }
            </ul>
            @if (d.operations) {
              <div class="d-flex flex-wrap gap-2">
                <button type="button" class="btn-pill btn-pill--plein" (click)="finances.telechargerEcritures(debut, fin, false)"><i-feather name="download" class="icon-16"></i-feather> Écritures en Excel</button>
                <button type="button" class="btn-pill btn-pill--contour" (click)="finances.telechargerEcritures(debut, fin, true)"><i-feather name="download" class="icon-16"></i-feather> Écritures en CSV</button>
              </div>
            }
            <p class="text-muted mt-3 mb-0">Les numéros de comptes se changent dans les <a routerLink="/universite/reglages-finances">réglages des finances</a>.</p>
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class EncaissementsComponent implements OnInit {
  readonly jour = aujourdHui();
  debut = `${this.jour.slice(0, 8)}01`;
  fin = this.jour;
  donnees: EncaissementsDto | null = null;
  erreur = '';
  readonly modes = LIBELLES_MODE;
  private lecture?: Subscription;

  constructor(readonly finances: FinancesService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.lecture?.unsubscribe();
    if (!this.debut || !this.fin) return;
    this.erreur = '';
    this.lecture = this.finances.encaissements(this.debut, this.fin).subscribe({
      next: (d) => (this.donnees = d),
      error: (e: Error) => {
        this.donnees = null;
        this.erreur = e.message;
      },
    });
  }
}
