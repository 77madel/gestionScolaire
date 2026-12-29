import { Component, Input } from '@angular/core';
import { STATUTS_DOSSIER, StatutDossier } from '@core';

/** Statut d'un dossier d'inscription, avec son motif s'il en a un. */
@Component({
  selector: 'app-statut-dossier',
  template: `<span [class]="statuts[statut].badge">{{ statuts[statut].libelle }}</span>
    @if (motif) { <div class="text-muted font-12 mt-1">{{ motif }}</div> }`,
  styleUrls: ['../_ui-ecole.scss'],
})
export class StatutDossierComponent {
  @Input({ required: true }) statut!: StatutDossier;
  @Input() motif: string | null = null;
  readonly statuts = STATUTS_DOSSIER;
}
