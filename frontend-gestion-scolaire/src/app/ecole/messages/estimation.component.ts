import { DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { CANAUX_MESSAGE, CanalMessageFamille, EstimationMessagesDto } from '@core';

/** Combien de familles, par quel chemin et à quel prix, avant d'envoyer. */
@Component({
  selector: 'app-estimation-messages',
  imports: [DecimalPipe],
  template: `
    <p class="mb-1"><strong>{{ e.destinataires }} {{ personnel ? (e.destinataires > 1 ? 'personnes' : 'personne') : e.destinataires > 1 ? 'familles' : 'famille' }}</strong>@if (e.cout) {, environ <strong>{{ e.cout | number }} F CFA</strong>}@else {, gratuit}.</p>
    <ul class="mb-0 ps-3">
      @if (e.dansApplication) { <li>{{ e.dansApplication }} dans l'application</li> }
      @for (c of canaux; track c) { @if (e.canaux[c]; as n) { <li>{{ n }} par {{ noms[c] }}</li> } }
      @if (e.sansMoyen) { <li class="text-danger">{{ e.sansMoyen }} sans aucun moyen de recevoir : ni compte, ni SMS, ni e-mail</li> }
    </ul>
    @if (e.resteBudget !== null && e.cout > e.resteBudget) {
      <p class="text-danger mt-2 mb-0">Il reste {{ e.resteBudget | number }} F CFA dans le budget du mois : une partie des messages ne partira pas.</p>
    }
  `,
})
export class EstimationMessagesComponent {
  @Input({ required: true }) e!: EstimationMessagesDto;
  @Input() personnel = false;
  readonly noms = CANAUX_MESSAGE;
  readonly canaux: CanalMessageFamille[] = ['WHATSAPP', 'SMS', 'EMAIL'];
}
