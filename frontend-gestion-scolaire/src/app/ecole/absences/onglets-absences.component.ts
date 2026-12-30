import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService, Role } from '@core';

/** Les pages des absences, l'une à côté de l'autre. */
@Component({
  selector: 'app-onglets-absences',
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
export class OngletsAbsencesComponent {
  readonly onglets = [
    { lien: '/ecole/absences', libelle: 'Du jour' }, { lien: '/ecole/absences/a-traiter', libelle: 'À traiter' }, { lien: '/ecole/absences/eleve', libelle: 'Par élève' },
    { lien: '/ecole/absences/recapitulatif', libelle: "État d'assiduité" },
  ];

  constructor(auth: AuthService) {
    if (auth.sessionValue?.role === Role.ADMINISTRATEUR) this.onglets.push({ lien: '/ecole/absences/reglages', libelle: 'Réglages' });
  }
}
