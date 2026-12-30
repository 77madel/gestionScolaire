import { Component, EventEmitter, Input, Output } from '@angular/core';
import { AbsencesEcoleService, FORMULAIRE, MOTIFS_ABSENCE, TypeMotifAbsence, executer } from '@core';
import { ChoixFichierComponent } from '../../ecole/partage/choix-fichier.component';

/** Le parent explique l'absence de son enfant ; une photo du mot ou du certificat aide l'école. */
@Component({
  selector: 'app-justifier-absence',
  imports: [FORMULAIRE, ChoixFichierComponent],
  template: `
    <form class="mt-3" (ngSubmit)="envoyer()">
      <label class="form-label" [for]="'raison' + absenceId">Raison</label>
      <select [id]="'raison' + absenceId" class="form-select champ-arrondi mb-2" name="type" [(ngModel)]="type" required><option value="" disabled>Choisir</option>@for (m of choix; track m) { <option [value]="m">{{ motifs[m] }}</option> }</select>
      <label class="form-label" [for]="'mot' + absenceId">Explication (facultatif)</label>
      <input [id]="'mot' + absenceId" class="form-control champ-arrondi mb-3" name="motif" [(ngModel)]="motif" maxlength="255">
      <app-choix-fichier nom="justificatif" [occupe]="occupe" (fichier)="fichier = $event" />
      @if (fichier) { <p class="small mt-2 mb-0">Pièce choisie : {{ fichier.name }}</p> }
      <p class="text-muted small mt-2">Votre réponse vaut pour toute la journée. L'école vous dira si elle l'accepte.</p>
      <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Envoyer à l'école</button>
    </form>
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class JustifierAbsenceComponent {
  @Input({ required: true }) absenceId = '';
  @Input({ required: true }) eleveId = '';
  @Output() envoye = new EventEmitter<void>();
  readonly motifs = MOTIFS_ABSENCE;
  readonly choix = [TypeMotifAbsence.MALADIE, TypeMotifAbsence.FAMILIAL, TypeMotifAbsence.AUTORISATION];
  type: TypeMotifAbsence | '' = '';
  motif = '';
  fichier: File | null = null;
  occupe = false;

  constructor(private service: AbsencesEcoleService) {}

  envoyer(): void {
    if (!this.type) return;
    this.occupe = true;
    executer(this.service.justifier(this.absenceId, this.eleveId, this.type, this.motif, this.fichier), () => this.envoye.emit(), () => (this.occupe = false));
  }
}
