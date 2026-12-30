import { DatePipe, DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import { CaisseDto, FORMULAIRE, FraisService, MODES, MaCaisseDto, STATUTS_CAISSE, confirmer, executer } from '@core';
import { RecusSansInternetComponent } from './recus-sans-internet.component';

/** Les espèces que l'on a en main : les compter à la fin de la journée. */
@Component({
  selector: 'app-ma-caisse',
  imports: [RecusSansInternetComponent, FORMULAIRE, DatePipe, DecimalPipe, FeatherModule, NgTemplateOutlet],
  templateUrl: './ma-caisse.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class MaCaisseComponent implements OnInit {
  readonly modes = MODES;
  readonly statuts = STATUTS_CAISSE;
  caisse: MaCaisseDto | null = null;
  /** Caisse que l'on compte. */
  ouverte: CaisseDto | null = null;
  compte: number | null = null;
  justification = '';
  enCours = false;
  erreur = '';

  constructor(private service: FraisService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.ouverte = null;
    this.service.maCaisse().subscribe({ next: (c) => (this.caisse = c), error: (e: Error) => (this.erreur = e.message) });
  }

  /** La somme attendue n'est pas répétée dans le champ : il faut vraiment compter. */
  compterUne(caisse: CaisseDto): void {
    this.ouverte = caisse;
    this.compte = null;
    this.justification = '';
  }

  ecart(c: CaisseDto): number {
    return this.compte === null ? 0 : this.compte - c.attendu;
  }

  enregistrer(c: CaisseDto): void {
    this.enCours = true;
    executer(this.service.compter(c.id, this.compte as number, this.justification).pipe(finalize(() => (this.enCours = false))), () => this.charger());
  }

  reprendre(c: CaisseDto): void {
    executer(confirmer('Reprendre cette caisse ?', 'Reprendre', 'Vous devrez la recompter.').pipe(switchMap(() => this.service.reprendre(c.id))), () => this.charger());
  }

  imprimer(c: CaisseDto): void {
    this.service.montrerCaisse(c);
  }
}
