import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, switchMap } from 'rxjs';
import { AbsencePersonnelDto, EnseignantDto, EnseignantService, FORMULAIRE, MOTIFS_ABSENCE_PERSONNEL, PersonnelEcoleService, STATUTS_ABSENCE_PERSONNEL, aujourdhui, confirmer, decalerJour, demanderTexte, executer } from '@core';
import { DeclarerAbsenceComponent } from './declarer-absence.component';
import { OngletsPersonnelComponent } from './onglets-personnel.component';

/** Absences et permissions : répondre à une demande, en noter une, puis choisir les remplaçants. */
@Component({
  selector: 'app-absences-personnel',
  imports: [DatePipe, FORMULAIRE, RouterLink, OngletsPersonnelComponent, DeclarerAbsenceComponent],
  template: `
    <section class="main-content">
      <app-onglets-personnel />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="d-flex flex-wrap gap-2 mb-3">
          <select class="form-select champ-arrondi w-auto" aria-label="Période" [(ngModel)]="periode" (ngModelChange)="charger()"><option value="venir">En cours et à venir</option><option value="passees">Six derniers mois</option></select>
          @if (!saisie) { <button type="button" class="btn-pill btn-pill--plein ms-auto" (click)="saisie = true">Noter une absence</button> }
        </div>
        @if (saisie) { <div class="carte-arrondie mb-3"><app-declarer-absence [enseignants]="enseignants" (fini)="saisie = false; $event && charger()" /></div> }
        @if (liste) {
          <div class="carte-arrondie">
            @for (a of liste; track a.id) {
              <div class="d-flex flex-wrap align-items-center gap-2 py-3" [class.border-top]="!$first">
                <div class="me-auto"><strong>{{ a.enseignant }}</strong><small class="d-block text-muted">{{ a.dateDebut === a.dateFin ? 'le ' : 'du ' }}{{ a.dateDebut | date: 'dd/MM/yyyy' }}@if (a.dateDebut !== a.dateFin) { au {{ a.dateFin | date: 'dd/MM/yyyy' }}}. {{ motifs[a.motif] }}{{ a.detail ? ' : ' + a.detail : '' }}@if (a.reponse) {. Réponse : {{ a.reponse }}}</small></div>
                <span class="badge-statut badge-statut--{{ statuts[a.statut].couleur }}">{{ statuts[a.statut].libelle }}</span>
                @if (a.statut === 'DECLAREE') {
                  <button type="button" class="btn-pill btn-pill--plein" (click)="accepter(a)">Accepter</button>
                  <button type="button" class="btn-pill btn-pill--contour" (click)="refuser(a)">Refuser</button>
                } @else {
                  @if (a.statut === 'ACCEPTEE' && a.dateFin >= jour) { <a class="btn-pill btn-pill--contour" routerLink="/ecole/emploi-du-temps" [queryParams]="{ onglet: 'remplacements', absent: a.enseignantId, du: a.dateDebut < jour ? jour : a.dateDebut, au: a.dateFin }">Remplacer ses cours</a> }
                  <button type="button" class="btn-icone btn-icone--rouge" title="Effacer" aria-label="Effacer" (click)="effacer(a)"><i class="fas fa-trash"></i></button>
                }
              </div>
            } @empty { <p class="text-muted mb-0">Aucune absence sur cette période.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class AbsencesPersonnelComponent implements OnInit {
  readonly motifs = MOTIFS_ABSENCE_PERSONNEL;
  readonly statuts = STATUTS_ABSENCE_PERSONNEL;
  readonly jour = aujourdhui();
  periode: 'venir' | 'passees' = 'venir';
  liste: AbsencePersonnelDto[] | null = null;
  enseignants: EnseignantDto[] = [];
  saisie = false;
  erreur = '';

  constructor(private service: PersonnelEcoleService, private enseignantsService: EnseignantService) {}

  ngOnInit(): void {
    this.enseignantsService.findAll({ size: 200 }).subscribe({ next: (p) => (this.enseignants = p.content.filter((e) => e.statut === 'ACTIF')), error: (e: Error) => (this.erreur = e.message) });
    this.charger();
  }

  charger(): void {
    const [du, au] = this.periode === 'venir' ? [this.jour, decalerJour(this.jour, 360)] : [decalerJour(this.jour, -180), decalerJour(this.jour, -1)];
    this.service.absences(du, au).subscribe({ next: (l) => (this.liste = l), error: (e: Error) => (this.erreur = e.message) });
  }

  accepter(a: AbsencePersonnelDto): void {
    this.faire(this.service.repondre(a.id, true));
  }

  refuser(a: AbsencePersonnelDto): void {
    this.faire(demanderTexte(`Pourquoi refuser l'absence de ${a.enseignant} ?`, 'Refuser', 255).pipe(switchMap((r) => this.service.repondre(a.id, false, r))));
  }

  effacer(a: AbsencePersonnelDto): void {
    this.faire(confirmer('Effacer cette absence ?', 'Effacer', "Les remplacements déjà choisis restent dans l'emploi du temps.").pipe(switchMap(() => this.service.retirerAbsence(a.id, false))));
  }

  private faire(action: Observable<void>): void {
    executer(action, () => this.charger());
  }
}
