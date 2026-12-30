import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService, Role } from '@core';

/** Conseil de fin d'année, orientation et réglages, l'un à côté de l'autre. */
@Component({
  selector: 'app-onglets-passage',
  imports: [RouterLink, RouterLinkActive],
  template: `
    <div class="onglet-segmente flex-wrap mb-3">
      @for (o of onglets; track o.lien) { <a class="onglet-segmente__bouton" [routerLink]="o.lien" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">{{ o.libelle }}</a> }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsPassageComponent {
  readonly onglets = [{ lien: '/ecole/decisions-fin-annee', libelle: 'Décisions' }, { lien: '/ecole/decisions-fin-annee/orientation', libelle: 'Orientation' }];

  constructor(auth: AuthService) {
    if (auth.sessionValue?.role === Role.ADMINISTRATEUR) this.onglets.push({ lien: '/ecole/decisions-fin-annee/reglages', libelle: 'Réglages' });
  }
}
