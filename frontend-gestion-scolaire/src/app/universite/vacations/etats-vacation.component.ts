import { DatePipe, DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import { aujourdHui } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ListeEtatsComponent } from './liste-etats.component';
import { ApercuEtatDto, EtatVacationDto, STATUTS_ENSEIGNANT } from './vacations.model';
import { VacationsService } from './vacations.service';

/** Heures approuvées à payer, et états déjà établis (EF-ENS-07). */
@Component({
  selector: 'app-etats-vacation',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, ChoixAnneeComponent, ListeEtatsComponent],
  templateUrl: './etats-vacation.component.html',
  styleUrls: ['../universite.scss'],
})
export class EtatsVacationComponent {
  annee: AnneeDto | null = null;
  jusquAu = aujourdHui();
  aPayer: ApercuEtatDto[] | null = null;
  etats: EtatVacationDto[] | null = null;
  ouvert = '';
  envoi = false;
  erreur = '';
  readonly aujourdHui = aujourdHui();
  readonly statuts = STATUTS_ENSEIGNANT;

  constructor(readonly service: VacationsService, private router: Router) {}

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.etats = null;
    this.service.etats(annee.id).subscribe({ next: (e) => (this.etats = e), error: (e: Error) => (this.erreur = e.message) });
    this.calculer();
  }

  calculer(): void {
    if (!this.annee || !this.jusquAu) return;
    this.erreur = '';
    this.aPayer = null;
    this.service.aPayer(this.annee.id, this.jusquAu).subscribe({ next: (a) => (this.aPayer = a), error: (e: Error) => (this.erreur = e.message) });
  }

  heures(a: ApercuEtatDto): number {
    return a.lignes.reduce((t, l) => t + l.payees, 0) / 60;
  }

  etablir(a: ApercuEtatDto): void {
    this.envoi = true;
    executer(
      confirmer(`Établir l'état de ${a.enseignant} ?`, 'Établir', `${a.net.toLocaleString('fr-FR')} FCFA à payer.`).pipe(
        switchMap(() => this.service.etablir(this.annee!.id, a.enseignantId, this.jusquAu)),
        finalize(() => (this.envoi = false))
      ),
      (d) => this.router.navigate(['/universite/etats-vacation', d.etat.id])
    );
  }
}
