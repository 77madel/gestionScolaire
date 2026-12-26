import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { Diffusion } from '../stages/stages.model';
import { ACCES, EtatExemplaire, ExemplaireDto, GENRES_OUVRAGE, OuvrageDetailDto, ReservationDto, disponibilite, etatExemplaire, etatReservation, reservable } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';
import { SaisieOuvrageComponent } from './saisie-ouvrage.component';

/** Notice d'un ouvrage, ses exemplaires et les lecteurs qui l'attendent. */
@Component({
  selector: 'app-ouvrage-detail',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, SaisieOuvrageComponent],
  templateUrl: './ouvrage-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class OuvrageDetailComponent implements OnInit {
  detail: OuvrageDetailDto | null = null;
  modifie = false;
  nombre = 1;
  code = '';
  accord: Diffusion = 'LIBRE';
  envoi = false;
  erreur = '';
  readonly genres = GENRES_OUVRAGE;
  readonly nomAcces = ACCES;
  readonly acces = Object.entries(ACCES) as [Diffusion, string][];
  readonly disponibilite = disponibilite;
  readonly reservable = reservable;
  readonly etat = etatExemplaire;
  readonly etatReservation = etatReservation;
  private readonly destroyRef = inject(DestroyRef);

  constructor(readonly service: BibliothequeService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(switchMap((p) => this.service.ouvrage(p.get('id')!)), takeUntilDestroyed(this.destroyRef))
      .subscribe({ next: (d) => this.montrer(d), error: (e: Error) => (this.erreur = e.message) });
  }

  montrer(d: OuvrageDetailDto): void {
    this.detail = d;
    this.modifie = false;
    this.nombre = 1;
    this.code = '';
    this.accord = d.ouvrage.diffusion;
  }

  ajouter(): void {
    this.agir(this.service.ajouter(this.id, this.code.trim() ? 1 : this.nombre, this.code.trim() || null));
  }

  changerEtat(e: ExemplaireDto, etat: EtatExemplaire): void {
    this.agir(confirmer(etat === 'EN_SERVICE' ? `Remettre ${e.code} en service ?` : `Retirer ${e.code} du service ?`, etat === 'EN_SERVICE' ? 'Remettre' : 'Retirer',
      etat === 'EN_SERVICE' ? '' : 'Il ne se prêtera plus. Son histoire reste.').pipe(switchMap(() => this.service.changerEtat(e.id, etat))));
  }

  joindre(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    if (fichier) this.agir(this.service.joindre(this.id, fichier));
    champ.value = '';
  }

  archiver(): void {
    const archive = !this.detail!.ouvrage.archive;
    this.agir(confirmer(archive ? 'Archiver cet ouvrage ?' : 'Remettre cet ouvrage au catalogue ?', archive ? 'Archiver' : 'Remettre', archive ? 'Les lecteurs ne le verront plus.' : '')
      .pipe(switchMap(() => this.service.archiver(this.id, archive))));
  }

  changerAccord(): void {
    this.agir(demanderTexte("Changer l'accord de l'auteur ?", 'Changer', 500, "Demande de l'auteur, date").pipe(switchMap((motif) => this.service.changerAccord(this.id, this.accord, motif))));
  }

  reserver(): void {
    this.agir(demanderTexte('Réserver pour quel lecteur ?', 'Réserver', 30, 'Matricule').pipe(switchMap((matricule) => this.service.reserverPour(this.id, matricule))));
  }

  annuler(r: ReservationDto): void {
    this.agir(confirmer(`Annuler la réservation de ${r.lecteur?.nom ?? 'ce lecteur'} ?`, 'Annuler la réservation')
      .pipe(switchMap(() => this.service.annulerReservation(r.id)), switchMap(() => this.service.ouvrage(this.id))));
  }

  private get id(): string {
    return this.detail!.ouvrage.id;
  }

  private agir(action: Observable<OuvrageDetailDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => this.montrer(d));
  }
}
