import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TableauDto, formater, longueurs, teinte } from './statistiques.model';

/** Un tableau du serveur : la colonne choisie porte aussi des barres, et les taux d'occupation se colorent. */
@Component({
  selector: 'app-tableau-statistique',
  imports: [RouterLink],
  template: `
    <div class="carte-arrondie">
      <h6 class="mb-1">{{ t.titre }}</h6>
      @if (t.note) { <p class="text-muted mb-2">{{ t.note }}</p> }
      <div class="table-responsive">
        <table class="table table-universite align-middle mb-0">
          <thead>
            <tr>@for (c of t.colonnes; track $index) { <th [class.text-end]="c.format !== 'TEXTE' && $index !== t.graphique">{{ c.titre }}</th> }</tr>
          </thead>
          <tbody>
            @for (l of t.lignes; track $index; let rang = $index) {
              <tr>
                @for (v of l.valeurs; track $index) {
                  @let texte = formater(v, t.colonnes[$index].format);
                  @if ($index === t.graphique) {
                    <td class="cellule-barre" [title]="l.valeurs[0] + ' : ' + texte">
                      @if (longueurs[rang]) { <span class="barre" [style.width]="'calc((100% - 7.5rem) * ' + longueurs[rang] / 100 + ')'"></span> }<span class="text-nowrap">{{ texte }}</span>
                    </td>
                  } @else if (t.colonnes[$index].format === 'TEXTE') {
                    <td>@if (l.lien && !$index) { <a [routerLink]="l.lien">{{ texte }}</a> } @else { {{ texte }} }</td>
                  } @else {
                    <td class="text-end text-nowrap" [style.background-color]="t.chaleur ? teinte(v).fond : null" [style.color]="t.chaleur ? teinte(v).texte : null"
                        [title]="t.chaleur ? t.colonnes[$index].titre + ', ' + l.valeurs[0] + ' : ' + texte : ''">{{ texte }}</td>
                  }
                }
              </tr>
            } @empty { <tr><td [attr.colspan]="t.colonnes.length" class="text-center text-muted py-4">Rien à compter pour le moment.</td></tr> }
          </tbody>
          @if (t.total && t.lignes.length) {
            <tfoot>
              <tr>@for (v of t.total; track $index) { <th class="text-nowrap" [class.text-end]="t.colonnes[$index].format !== 'TEXTE' && $index !== t.graphique">{{ v === null && $index ? '' : formater(v, t.colonnes[$index].format) }}</th> }</tr>
            </tfoot>
          }
        </table>
      </div>
    </div>
  `,
  styles: `
    .cellule-barre { min-width: 15rem; white-space: nowrap; }
    .barre { display: inline-block; height: 14px; margin-right: 0.5rem; vertical-align: middle; border-radius: 0 4px 4px 0; background: #338ced; }
  `,
  styleUrls: ['../universite.scss'],
})
export class TableauStatistiqueComponent {
  t!: TableauDto;
  longueurs: number[] = [];
  readonly formater = formater;
  readonly teinte = teinte;

  @Input({ required: true }) set tableau(tableau: TableauDto) {
    this.t = tableau;
    this.longueurs = longueurs(tableau);
  }
}
