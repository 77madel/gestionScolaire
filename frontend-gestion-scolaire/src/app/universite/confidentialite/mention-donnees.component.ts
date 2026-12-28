import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Information donnée avant de recueillir des données personnelles (ENF-DCP-02). */
@Component({
  selector: 'app-mention-donnees',
  imports: [RouterLink],
  template: `<p class="text-muted small">L'université utilise ces informations pour votre candidature et votre scolarité.
    <a [routerLink]="['/donnees-personnelles', universite]" target="_blank">Vos données personnelles et vos droits</a></p>`,
})
export class MentionDonneesComponent {
  @Input({ required: true }) universite = '';
}
