import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { switchMap } from 'rxjs';
import { AuthService, CaisseDetailDto, CaisseDto, FORMULAIRE, FraisService, STATUTS_CAISSE, aujourdhui, confirmer, demanderTexte, executer } from '@core';

/** Contrôle des caisses comptées, par une autre personne que celle qui a encaissé. */
@Component({
  selector: 'app-caisses',
  imports: [FORMULAIRE, DatePipe, DecimalPipe],
  templateUrl: './caisses.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class CaissesComponent implements OnInit {
  readonly statuts = STATUTS_CAISSE;
  readonly jour = aujourdhui();
  debut = `${this.jour.slice(0, 8)}01`;
  fin = this.jour;
  caisses: CaisseDto[] | null = null;
  detail: CaisseDetailDto | null = null;
  erreur = '';
  readonly moi: string | undefined;

  constructor(private service: FraisService, auth: AuthService) {
    this.moi = auth.sessionValue?.userId;
  }

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.erreur = '';
    this.detail = null;
    this.service.caissesDeLaPeriode(this.debut, this.fin).subscribe({ next: (c) => (this.caisses = c), error: (e: Error) => (this.erreur = e.message) });
  }

  ouvrir(c: CaisseDto): void {
    if (this.detail?.caisse.id === c.id) this.detail = null;
    else executer(this.service.caisse(c.id), (d) => (this.detail = d));
  }

  valider(c: CaisseDto): void {
    executer(
      confirmer('Valider cette caisse ?', 'Valider', c.ecart ? `L'écart de ${c.ecart.toLocaleString('fr-FR')} FCFA est accepté. La caisse ne changera plus.` : 'Elle ne changera plus.').pipe(switchMap(() => this.service.valider(c.id))),
      () => this.charger()
    );
  }

  renvoyer(c: CaisseDto): void {
    executer(demanderTexte(`Faire recompter ${c.caissier} ?`, 'Renvoyer', 300, 'Motif').pipe(switchMap((motif) => this.service.renvoyer(c.id, motif))), () => this.charger());
  }

  imprimer(c: CaisseDto): void {
    this.service.montrerCaisse(c);
  }
}
