import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { RessemblanceDto, naissance } from '@core';

/** Élèves déjà enregistrés qui ressemblent à celui-ci : à ouvrir à côté pour comparer. */
@Component({
  selector: 'app-doublons',
  imports: [RouterLink],
  template: `
    @if (doublons.length) {
      <div class="alert alert-warning mb-3">
        <strong>{{ doublons.length > 1 ? 'Ces élèves déjà enregistrés lui ressemblent' : 'Cet élève déjà enregistré lui ressemble' }} :</strong>
        <ul class="mb-0 ps-3">
          @for (d of doublons; track d.id) {
            <li><a [routerLink]="['/ecole/eleves', d.id, 'fiche']" target="_blank">{{ d.prenom }} {{ d.nom }}</a> ({{ d.matricule }}), né(e) {{ quand(d) }} :
              {{ d.raisons.join(', ') }}@if (d.nomPere || d.nomMere) {. Parents : {{ [d.nomPere, d.nomMere].filter(connu).join(' et ') }}}</li>
          }
        </ul>
      </div>
    }`,
})
export class DoublonsComponent {
  @Input({ required: true }) doublons: RessemblanceDto[] = [];
  readonly connu = Boolean;

  quand(d: RessemblanceDto): string {
    return d.naissanceApproximative ? naissance(d) : `le ${naissance(d)}`;
  }
}
