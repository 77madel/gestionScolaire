import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService, Role } from '@core';

/** Les pages des bulletins, l'une à côté de l'autre. Les retenues et les réglages ne regardent que la direction. */
@Component({
  selector: 'app-onglets-bulletins',
  imports: [RouterLink, RouterLinkActive],
  template: `
    @if (onglets.length > 1) {
      <div class="onglet-segmente flex-wrap mb-3">
        @for (o of onglets; track o.lien) {
          <a class="onglet-segmente__bouton" [routerLink]="o.lien" routerLinkActive="onglet-segmente__bouton--actif" [routerLinkActiveOptions]="{ exact: true }">{{ o.libelle }}</a>
        }
      </div>
    }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class OngletsBulletinsComponent {
  readonly onglets = [{ lien: '/ecole/bulletins', libelle: 'Classes' }];

  constructor(auth: AuthService) {
    if (auth.sessionValue?.role === Role.ADMINISTRATEUR) this.onglets.push({ lien: '/ecole/bulletins/retenus', libelle: 'Bulletins retenus' }, { lien: '/ecole/bulletins/reglages', libelle: 'Réglages' });
  }
}
