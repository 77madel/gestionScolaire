import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AbsencePersonnelDto, MOTIFS_ABSENCE_PERSONNEL, PersonnelEcoleService, STATUTS_ABSENCE_PERSONNEL, aujourdhui, confirmer, derniersMois, executer } from '@core';
import { DeclarerAbsenceComponent } from './declarer-absence.component';
import { DossierPersonnelComponent } from './dossier-personnel.component';
import { HeuresEnseignantComponent } from './heures-enseignant.component';

/** L'enseignant suit ses heures, déclare ses absences et retrouve ses contrats. */
@Component({
  selector: 'app-mon-dossier',
  imports: [DatePipe, FormsModule, RouterLink, HeuresEnseignantComponent, DeclarerAbsenceComponent, DossierPersonnelComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Mes heures et absences</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/espace-enseignant/tableau-de-bord"><i class="fas fa-home font-17"></i></a></li>
      </ul>
      <div class="section-body">
        <div class="carte-arrondie mb-3">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-2"><h6 class="me-auto mb-0">Mes heures</h6>
            <select class="form-select champ-arrondi w-auto" aria-label="Mois" [(ngModel)]="mois">@for (m of listeMois; track m.valeur) { <option [value]="m.valeur">{{ m.libelle }}</option> }</select></div>
          <app-heures-enseignant [mois]="mois" />
        </div>
        <div class="carte-arrondie mb-3">
          <h6>Mes absences</h6>
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @for (a of absences; track a.id) {
            <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
              <div class="me-auto"><strong>{{ a.dateDebut === a.dateFin ? 'Le ' : 'Du ' }}{{ a.dateDebut | date: 'dd/MM/yyyy' }}@if (a.dateDebut !== a.dateFin) { au {{ a.dateFin | date: 'dd/MM/yyyy' }}}</strong><small class="d-block text-muted">{{ motifs[a.motif] }}{{ a.detail ? ' : ' + a.detail : '' }}@if (a.reponse) {. Réponse : {{ a.reponse }}}</small></div>
              <span class="badge-statut badge-statut--{{ statuts[a.statut].couleur }}">{{ statuts[a.statut].libelle }}</span>
              @if (a.statut === 'DECLAREE') { <button type="button" class="btn-pill btn-pill--contour" (click)="retirer(a)">Retirer</button> }
            </div>
          } @empty { <p class="text-muted">Aucune absence déclarée.</p> }
          @if (saisie) { <div class="border-top pt-3"><app-declarer-absence (fini)="saisie = false; $event && charger()" /></div> }
          @else { <button type="button" class="btn-pill btn-pill--contour mt-2" (click)="saisie = true">Déclarer une absence</button> }
        </div>
        <div class="carte-arrondie"><app-dossier-personnel /></div>
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class MonDossierComponent implements OnInit {
  readonly motifs = MOTIFS_ABSENCE_PERSONNEL;
  readonly statuts = STATUTS_ABSENCE_PERSONNEL;
  readonly listeMois = derniersMois(aujourdhui());
  mois = this.listeMois[0].valeur;
  absences: AbsencePersonnelDto[] = [];
  saisie = false;
  erreur = '';

  constructor(private service: PersonnelEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.mesAbsences().subscribe({ next: (a) => (this.absences = a), error: (e: Error) => (this.erreur = e.message) });
  }

  retirer(a: AbsencePersonnelDto): void {
    executer(confirmer('Retirer cette demande ?', 'Retirer').pipe(switchMap(() => this.service.retirerAbsence(a.id, true))), () => this.charger());
  }
}
