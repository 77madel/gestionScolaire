import { DecimalPipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { forkJoin, of } from 'rxjs';
import { AnneeScolaireDto, DepenseService, DroitsEcoleService, FORMULAIRE, FRAIS, FraisService, StatistiqueDepenseDto, StatistiqueFinanciereDto, aujourdhui } from '@core';

/** Recettes de l'année et journal du comptable. */
@Component({
  selector: 'app-statistiques-financieres',
  imports: [FORMULAIRE, DecimalPipe, FeatherModule, RouterLink],
  templateUrl: './statistiques-financieres.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class StatistiquesFinancieresComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  readonly frais = FRAIS;
  readonly jour = aujourdhui();
  stats: StatistiqueFinanciereDto | null = null;
  depenses: StatistiqueDepenseDto | null = null;
  erreur = '';
  debut = `${this.jour.slice(0, 8)}01`;
  fin = this.jour;

  constructor(private service: FraisService, private depensesService: DepenseService, private droits: DroitsEcoleService) {}

  ngOnChanges(): void {
    this.stats = null;
    this.erreur = '';
    forkJoin({ stats: this.service.statistiques(this.annee.id), depenses: this.droits.peut('DEPENSES') ? this.depensesService.statistiques(this.annee.id) : of(null) }).subscribe({
      next: (r) => {
        this.stats = r.stats;
        this.depenses = r.depenses;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  exporter(csv: boolean): void {
    this.service.exporterEcritures(this.debut, this.fin, csv);
  }
}
