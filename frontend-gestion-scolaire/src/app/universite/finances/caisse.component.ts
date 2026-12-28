import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { executer } from '../confirmation';
import { CaisseDetailDto, CaisseDto, LIBELLES_MODE, MONTANT_MAX, MaCaisseDto } from './finances.model';
import { FinancesService } from './finances.service';
import { LignesCaisseComponent } from './lignes-caisse.component';
import { SiDroitDirective } from '../droits/si-droit.directive';

/** Caisse du jour de chaque caissier, et historique des caisses (EF-FIN-09). */
@Component({
  selector: 'app-caisse',
  imports: [SiDroitDirective, DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, LignesCaisseComponent],
  templateUrl: './caisse.component.html',
  styleUrls: ['../universite.scss'],
})
export class CaisseComponent implements OnInit {
  mienne: MaCaisseDto | null = null;
  caisses: CaisseDto[] | null = null;
  detail: CaisseDetailDto | null = null;
  readonly jour = aujourdHui();
  debut = decaler(this.jour, { jours: -30 });
  fin = this.jour;
  fond: number | null = 0;
  /** Espèces comptées ; null tant que la fermeture n'est pas commencée. */
  fermeture: { compte: number | null; explication: string } | null = null;
  envoi = false;
  erreur = '';
  readonly montantMax = MONTANT_MAX;
  readonly modes = LIBELLES_MODE;

  constructor(readonly finances: FinancesService) {}

  ngOnInit(): void {
    this.finances.maCaisse().subscribe({ next: (m) => (this.mienne = m), error: (e: Error) => (this.erreur = e.message) });
    this.lister();
  }

  lister(): void {
    if (!this.debut || !this.fin) return;
    this.detail = null;
    this.finances.caisses(this.debut, this.fin).subscribe({ next: (c) => (this.caisses = c), error: (e: Error) => (this.erreur = e.message) });
  }

  ouvrir(): void {
    this.envoi = true;
    executer(this.finances.ouvrirCaisse(this.fond ?? 0).pipe(finalize(() => (this.envoi = false))), (m) => {
      this.mienne = m;
      this.lister();
    });
  }

  ecart(caisse: CaisseDto): number {
    return (this.fermeture?.compte ?? caisse.attendu) - caisse.attendu;
  }

  fermer(caisse: CaisseDto): void {
    const f = this.fermeture;
    if (!f || f.compte === null) return;
    this.envoi = true;
    executer(this.finances.fermerCaisse(caisse.id, f.compte, f.explication).pipe(finalize(() => (this.envoi = false))), (fermee) => {
      this.fermeture = null;
      this.finances.maCaisse().subscribe({ next: (m) => (this.mienne = m), error: (e: Error) => (this.erreur = e.message) });
      this.lister();
      this.detail = fermee;
    });
  }

  voir(caisse: CaisseDto): void {
    executer(this.finances.caisse(caisse.id), (d) => (this.detail = d));
  }
}
