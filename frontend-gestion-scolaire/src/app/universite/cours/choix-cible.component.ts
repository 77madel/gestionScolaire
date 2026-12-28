import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { GroupeCoursDto, SeanceCoursDto, nomSeance } from './cours.model';

/** À qui le document s'adresse : tout le cours, un groupe ou les étudiants d'une séance. */
@Component({
  selector: 'app-choix-cible',
  imports: [FormsModule],
  template: `
    <label class="form-label mb-0" for="cible">Pour qui *</label>
    <select id="cible" class="form-select" [ngModel]="cible" (ngModelChange)="cibleChange.emit($event)" [disabled]="fige">
      <option value="">Tout le cours</option>
      @if (absente) { <option [value]="cible">{{ nomActuel }}</option> }
      @if (groupes.length) { <optgroup label="Un groupe">@for (g of groupes; track g.id) { <option [value]="'g:' + g.id">{{ g.nom }}</option> }</optgroup> }
      @if (seances.length) { <optgroup label="Une séance">@for (s of seances; track s.id) { <option [value]="'s:' + s.id">{{ nom(s) }}</option> }</optgroup> }
    </select>`,
})
export class ChoixCibleComponent {
  @Input() cible = '';
  @Input() groupes: GroupeCoursDto[] = [];
  @Input() seances: SeanceCoursDto[] = [];
  /** Nom du destinataire enregistré, s'il n'est plus dans les listes : séance reportée, groupe d'un collègue. */
  @Input() nomActuel = '';
  @Input() fige = false;
  @Output() cibleChange = new EventEmitter<string>();
  readonly nom = nomSeance;

  get absente(): boolean {
    return !!this.cible && ![...this.groupes.map((g) => `g:${g.id}`), ...this.seances.map((s) => `s:${s.id}`)].includes(this.cible);
  }
}
