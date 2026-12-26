import { DatePipe } from '@angular/common';
import { Component, OnInit, ViewChild } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, executer } from '../confirmation';
import { LecteurDto, OuvrageDto, PretDto, ReservationDto, etatPret, etatReservation } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';
import { ListeOuvragesComponent } from './liste-ouvrages.component';

/** Livres empruntés et réservés par l'étudiant ou l'enseignant connecté, et catalogue. */
@Component({
  selector: 'app-ma-bibliotheque',
  imports: [DatePipe, FeatherModule, ListeOuvragesComponent],
  templateUrl: './ma-bibliotheque.component.html',
  styleUrls: ['../universite.scss'],
})
export class MaBibliothequeComponent implements OnInit {
  @ViewChild(ListeOuvragesComponent) liste?: ListeOuvragesComponent;
  fiche: LecteurDto | null = null;
  dejaPris: string[] = [];
  envoi = false;
  erreur = '';
  readonly etat = etatPret;
  readonly etatReservation = etatReservation;

  constructor(private service: BibliothequeService) {}

  ngOnInit(): void {
    this.service.moi().subscribe({ next: (f) => this.montrer(f), error: (e: Error) => (this.erreur = e.message) });
  }

  private montrer(f: LecteurDto): void {
    this.fiche = f;
    this.dejaPris = [...f.prets, ...f.reservations].map((x) => x.ouvrageId);
  }

  prolonger(p: PretDto): void {
    this.agir(this.service.prolonger(p.id, true));
  }

  reserver(o: OuvrageDto): void {
    this.agir(confirmer(`Réserver « ${o.titre} » ?`, 'Réserver', 'Tu recevras un message quand un exemplaire sera mis de côté pour toi.').pipe(switchMap(() => this.service.reserver(o.id))));
  }

  annuler(r: ReservationDto): void {
    this.agir(confirmer(`Annuler ta réservation de « ${r.titre} » ?`, 'Annuler la réservation').pipe(switchMap(() => this.service.annulerLaMienne(r.id))));
  }

  private agir(action: Observable<LecteurDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (f) => {
      this.montrer(f);
      this.liste?.recharger();
    });
  }
}
