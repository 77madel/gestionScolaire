import { Component, EventEmitter, Input, Output } from '@angular/core';
import { AbsencePersonnelSaisieDto, EnseignantDto, FORMULAIRE, MOTIFS_ABSENCE_PERSONNEL, MotifAbsencePersonnel, PersonnelEcoleService, aujourdhui, executer } from '@core';

/** Noter l'absence d'un enseignant, ou déclarer la sienne quand la liste est vide. */
@Component({
  selector: 'app-declarer-absence',
  imports: [FORMULAIRE],
  template: `
    <form class="d-flex flex-wrap align-items-end gap-2" (ngSubmit)="envoyer()">
      @if (enseignants) {
        <div><label class="form-label" for="enseignant">Enseignant *</label><select id="enseignant" name="enseignant" class="form-select champ-arrondi" required [(ngModel)]="a.enseignantId"><option [ngValue]="null" disabled>Choisir</option>@for (e of enseignants; track e.id) { <option [ngValue]="e.id">{{ e.nom }} {{ e.prenom }}</option> }</select></div>
      }
      <div><label class="form-label" for="du">Du *</label><input id="du" name="du" type="date" class="form-control champ-arrondi" required [(ngModel)]="a.dateDebut" (ngModelChange)="a.dateFin = a.dateFin < a.dateDebut ? a.dateDebut : a.dateFin"></div>
      <div><label class="form-label" for="au">Au *</label><input id="au" name="au" type="date" class="form-control champ-arrondi" required [min]="a.dateDebut" [(ngModel)]="a.dateFin"></div>
      <div><label class="form-label" for="motif">Motif *</label><select id="motif" name="motif" class="form-select champ-arrondi" required [(ngModel)]="a.motif">@for (m of motifs; track m) { <option [value]="m">{{ libelles[m] }}</option> }</select></div>
      <div class="flex-grow-1"><label class="form-label" for="detail">Précision</label><input id="detail" name="detail" class="form-control champ-arrondi" maxlength="255" [(ngModel)]="a.detail"></div>
      <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">{{ enseignants ? 'Noter' : 'Envoyer' }}</button>
      <button type="button" class="btn-pill btn-pill--contour" (click)="fini.emit(false)">Annuler</button>
    </form>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class DeclarerAbsenceComponent {
  @Input() enseignants: EnseignantDto[] | null = null;
  /** Vrai si une absence a été notée. */
  @Output() fini = new EventEmitter<boolean>();
  readonly libelles = MOTIFS_ABSENCE_PERSONNEL;
  readonly motifs = Object.keys(MOTIFS_ABSENCE_PERSONNEL) as MotifAbsencePersonnel[];
  a: AbsencePersonnelSaisieDto = { enseignantId: null, dateDebut: aujourdhui(), dateFin: aujourdhui(), motif: 'MALADIE', detail: null };
  occupe = false;

  constructor(private service: PersonnelEcoleService) {}

  envoyer(): void {
    this.occupe = true;
    executer(this.service.noterAbsence(this.a), () => this.fini.emit(true), () => (this.occupe = false));
  }
}
