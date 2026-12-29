import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService, Role } from '@core';

/** Les pages des messages, l'une à côté de l'autre. */
@Component({
  selector: 'app-onglets-messages',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <div class="onglet-segmente flex-wrap mb-3">
      @for (o of onglets; track o.lien) {
        <a class="onglet-segmente__bouton" [routerLink]="o.lien" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">{{ o.libelle }}</a>
      }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsMessagesComponent {
  readonly onglets = [{ lien: '/ecole/messages', libelle: 'Annonces' }, { lien: '/ecole/messages/rendez-vous', libelle: 'Rendez-vous' }, { lien: '/ecole/messages/historique', libelle: 'Messages envoyés' }];

  constructor(auth: AuthService) {
    if (auth.sessionValue?.role === Role.ADMINISTRATEUR) this.onglets.push({ lien: '/ecole/messages/reglages', libelle: 'Réglages' });
  }
}
