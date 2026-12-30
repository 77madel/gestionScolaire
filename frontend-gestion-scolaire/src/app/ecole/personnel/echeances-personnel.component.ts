import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EcheancePersonnelDto, PersonnelEcoleService, aujourdhui } from '@core';
import { OngletsPersonnelComponent } from './onglets-personnel.component';

/** Contrats et pièces qui finissent bientôt, ou déjà finis et pas remplacés. */
@Component({
  selector: 'app-echeances-personnel',
  imports: [DatePipe, RouterLink, OngletsPersonnelComponent],
  template: `
    <section class="main-content">
      <app-onglets-personnel />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (liste) {
          <div class="carte-arrondie">
            @for (e of liste; track $index) {
              <div class="d-flex flex-wrap align-items-center gap-2 py-3" [class.border-top]="!$first">
                <div class="me-auto"><strong>{{ e.enseignant }}</strong><small class="d-block text-muted">{{ e.quoi }}, jusqu'au {{ e.le | date: 'dd/MM/yyyy' }}</small></div>
                <span class="badge-statut" [class.badge-statut--rouge]="e.le < jour" [class.badge-statut--orange]="e.le >= jour">{{ e.le < jour ? 'Dépassé' : 'Bientôt' }}</span>
                <a class="btn-pill btn-pill--contour" [routerLink]="['/ecole/enseignants', e.enseignantId, 'fiche']" [queryParams]="{ onglet: 'dossier' }">Ouvrir le dossier</a>
              </div>
            } @empty { <p class="text-muted mb-0">Rien à renouveler pour le moment. Les contrats et les pièces se notent dans la fiche de chaque enseignant.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class EcheancesPersonnelComponent implements OnInit {
  readonly jour = aujourdhui();
  liste: EcheancePersonnelDto[] | null = null;
  erreur = '';

  constructor(private service: PersonnelEcoleService) {}

  ngOnInit(): void {
    this.service.echeances().subscribe({ next: (l) => (this.liste = l), error: (e: Error) => (this.erreur = e.message) });
  }
}
