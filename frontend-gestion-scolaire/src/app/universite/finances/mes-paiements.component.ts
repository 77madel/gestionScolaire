import { Component, OnInit } from '@angular/core';
import { ComptesEtudiantComponent } from './comptes-etudiant.component';
import { MonCompteDto } from './finances.model';
import { FinancesService } from './finances.service';

/** Ce que l'étudiant doit, ce qu'il a payé et ses reçus (PR-20). */
@Component({
  selector: 'app-mes-paiements',
  imports: [ComptesEtudiantComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Paiements</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (comptes) { <app-comptes-etudiant [comptes]="comptes" (recu)="finances.telechargerMonRecu($event.inscriptionId, $event.operation.id, $event.operation.numero)"></app-comptes-etudiant> }
        @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
})
export class MesPaiementsComponent implements OnInit {
  comptes: MonCompteDto[] | null = null;
  erreur = '';

  constructor(readonly finances: FinancesService) {}

  ngOnInit(): void {
    this.finances.mesPaiements().subscribe({ next: (c) => (this.comptes = c), error: (e: Error) => (this.erreur = e.message) });
  }
}
