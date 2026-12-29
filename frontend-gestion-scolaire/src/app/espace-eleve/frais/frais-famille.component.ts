import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { forkJoin } from 'rxjs';
import { AnneeScolaireService, FRAIS, FraisService, MODES, RecuDto, SituationPaiementDto, TuteurDto, TuteurService } from '@core';
import { SituationComponent } from '../../ecole/paiements-scolarite/situation.component';

/** Ce qu'un parent doit, et tous ses reçus, enfant par enfant. */
@Component({
  selector: 'app-frais-famille',
  imports: [FormsModule, DatePipe, DecimalPipe, SituationComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Frais de scolarité</h5></li></ul>
      <div class="section-body">
        @if (enfants.length > 1) {
          <select class="form-select champ-arrondi w-auto mb-3" [(ngModel)]="eleveId" (ngModelChange)="charger()" aria-label="Enfant">
            @for (e of enfants; track e.eleveId) { <option [value]="e.eleveId">{{ e.eleveNomComplet }}</option> }
          </select>
        } @else if (enfants.length) { <h6 class="mb-3">{{ enfants[0].eleveNomComplet }}</h6> }
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (situation) {
          <div class="carte-arrondie mb-3"><app-situation [situation]="situation" [famille]="true"></app-situation></div>
          <div class="carte-arrondie">
            <h6 class="mb-3">Mes reçus</h6>
            @for (r of recus; track r.id) {
              <div class="d-flex flex-wrap align-items-center gap-2 py-2 border-bottom">
                <span class="flex-grow-1"><strong>{{ r.montant | number }} FCFA</strong>, {{ r.datePaiement | date: 'dd/MM/yyyy' }}
                  @if (r.annuleLe) { <span class="badge-statut badge-statut--rouge">Annulé</span> } @else if (r.remboursement === 'RENDU') { <span class="badge-statut badge-statut--rouge">Remboursé</span> }
                  <small class="text-muted d-block">{{ r.numeroRecu }}, {{ objet(r) }}{{ r.mode ? ', ' + modes[r.mode] : '' }}</small></span>
                <button type="button" class="btn-pill btn-pill--contour" (click)="ouvrir(r)">Voir le reçu</button>
              </div>
            } @empty { <p class="text-muted mb-0">Aucun paiement enregistré cette année.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class FraisFamilleComponent implements OnInit {
  readonly modes = MODES;
  enfants: TuteurDto[] = [];
  eleveId = '';
  situation: SituationPaiementDto | null = null;
  recus: RecuDto[] = [];
  erreur = '';
  private anneeId = '';

  constructor(private service: FraisService, private tuteurs: TuteurService, private annees: AnneeScolaireService) {}

  ngOnInit(): void {
    forkJoin({ enfants: this.tuteurs.moi(), annee: this.annees.findActive() }).subscribe({
      next: ({ enfants, annee }) => {
        this.enfants = enfants;
        this.anneeId = annee.id;
        this.eleveId = enfants[0]?.eleveId ?? '';
        if (this.eleveId) this.charger();
        else this.erreur = "Aucun enfant n'est rattaché à ce compte.";
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  charger(): void {
    this.erreur = '';
    this.situation = null;
    const demande = this.eleveId;
    forkJoin({ situation: this.service.situation(demande, this.anneeId), recus: this.service.recus(demande, this.anneeId) }).subscribe({
      next: (r) => {
        if (demande !== this.eleveId) return;
        this.situation = r.situation;
        this.recus = r.recus;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  objet(r: RecuDto): string {
    return r.parts.map((p) => FRAIS[p.type]).join(' + ');
  }

  ouvrir(r: RecuDto): void {
    this.service.montrerRecu(r);
  }
}
