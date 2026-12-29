import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { BarreDto, FormeGraphique, PALIERS, TableauDto, barres, colonneGraphique, formater, forme, teinte } from './statistiques.model';

/** Un tableau du serveur, montré d'abord en graphique quand il s'y prête ; tous les chiffres restent dans la vue en tableau. */
@Component({
  selector: 'app-tableau-statistique',
  imports: [RouterLink, FeatherModule],
  templateUrl: './tableau-statistique.component.html',
  styleUrls: ['../universite.scss', './statistiques.scss'],
})
export class TableauStatistiqueComponent {
  t!: TableauDto;
  graphique: FormeGraphique = null;
  barres: BarreDto[] = [];
  comparable = false;
  enTaux = false;
  enTableau = false;
  tout = false;
  readonly LIMITE = 8;
  readonly paliers = PALIERS;
  readonly formater = formater;
  readonly teinte = teinte;

  @Input() annee = '';
  @Input() anneePrecedente: string | null = null;

  @Input({ required: true }) set tableau(tableau: TableauDto) {
    this.t = tableau;
    this.graphique = forme(tableau);
    this.barres = barres(tableau);
    this.comparable = this.barres.some((b) => b.precedent !== null);
    this.enTaux = tableau.colonnes[colonneGraphique(tableau) ?? 0].format === 'TAUX';
  }

  get visibles(): BarreDto[] {
    return this.tout ? this.barres : this.barres.slice(0, this.LIMITE);
  }
}
