import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, OnInit, Output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, filter, from, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { ADeciderDto, FRAIS, FraisService, MODES, ModePaiement, REMISES, RecuDto, RemiseDto, confirmer, demanderTexte, executer } from '@core';

/** Ce que seule la direction décide : réductions, annulations et remboursements. */
@Component({
  selector: 'app-finances-a-decider',
  imports: [DatePipe, DecimalPipe, RouterLink],
  templateUrl: './a-decider.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class ADeciderComponent implements OnInit {
  @Output() modifie = new EventEmitter<void>();
  readonly frais = FRAIS;
  readonly types = REMISES;
  liste: ADeciderDto | null = null;
  erreur = '';

  constructor(private service: FraisService) {}

  ngOnInit(): void {
    this.charger();
  }

  private charger(): void {
    this.service.aDecider().subscribe({ next: (l) => (this.liste = l), error: (e: Error) => (this.erreur = e.message) });
  }

  private suivre(action: Observable<unknown>): void {
    executer(action, () => {
      this.charger();
      this.modifie.emit();
    });
  }

  accorder(r: RemiseDto): void {
    this.suivre(this.service.repondreRemise(r.id, 'accorder'));
  }

  refuser(r: RemiseDto): void {
    this.suivre(demanderTexte('Refuser cette réduction ?', 'Refuser', 300, 'Motif').pipe(switchMap((motif) => this.service.repondreRemise(r.id, 'refuser', motif))));
  }

  annuler(r: RecuDto): void {
    this.suivre(confirmer(`Annuler le reçu ${r.numeroRecu} ?`, 'Annuler le reçu', 'La somme sera de nouveau due. Le reçu garde son numéro.').pipe(switchMap(() => this.service.repondreAnnulation(r.id, 'accepter'))));
  }

  garderLeRecu(r: RecuDto): void {
    this.suivre(this.service.repondreAnnulation(r.id, 'refuser'));
  }

  rendre(r: RecuDto): void {
    this.suivre(
      from(Swal.fire({
        title: `Rendre ${r.montant.toLocaleString('fr-FR')} FCFA ?`, text: 'Comment rendez-vous cet argent ?', input: 'select', inputOptions: MODES, inputValue: r.mode ?? 'ESPECES', showCancelButton: true,
        confirmButtonText: "J'ai rendu l'argent", cancelButtonText: 'Fermer',
      })).pipe(
        filter((x) => x.isConfirmed),
        switchMap((x) => this.service.rembourser(r.id, 'RENDU', x.value as ModePaiement, 'Inscription refusée'))
      )
    );
  }

  garder(r: RecuDto): void {
    this.suivre(demanderTexte("Garder cet argent dans l'école ?", 'Garder', 300, 'Motif').pipe(switchMap((motif) => this.service.rembourser(r.id, 'GARDE', null, motif))));
  }
}
