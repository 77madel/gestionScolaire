import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import { aujourdHui } from '../bornes-dates';
import { demanderTexte, executer } from '../confirmation';
import { LIBELLES_MODE, MODES_SAISIE } from '../finances/finances.model';
import { nommerGroupes } from '../planning/planning.model';
import { ScolariteService } from '../scolarite.service';
import { EtatDetailDto, PaiementEtatDto, STATUTS_ETAT } from './vacations.model';
import { VacationsService } from './vacations.service';

/** Un état de vacation : ses séances, son montant et son paiement. */
@Component({
  selector: 'app-etat-vacation-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink],
  templateUrl: './etat-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class EtatVacationDetailComponent implements OnInit {
  detail: EtatDetailDto | null = null;
  paiement: PaiementEtatDto | null = null;
  envoi = false;
  erreur = '';
  readonly aujourdHui = aujourdHui();
  readonly statuts = STATUTS_ETAT;
  readonly modes = LIBELLES_MODE;
  readonly codesMode = MODES_SAISIE;
  readonly nommer = nommerGroupes;
  private readonly destruction = inject(DestroyRef);

  constructor(readonly service: VacationsService, readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.route.paramMap
      .pipe(switchMap((p) => this.service.etat(p.get('id')!)), takeUntilDestroyed(this.destruction))
      .subscribe({ next: (d) => (this.detail = d), error: (e: Error) => (this.erreur = e.message) });
  }

  payer(): void {
    const p = this.paiement!;
    this.envoi = true;
    executer(this.service.payer(this.detail!.etat.id, { ...p, reference: p.reference?.trim() || null }).pipe(finalize(() => (this.envoi = false))), (d) => {
      this.detail = d;
      this.paiement = null;
    });
  }

  annuler(): void {
    executer(demanderTexte('Pourquoi annuler cet état ?', 'Annuler l’état', 500).pipe(switchMap((motif) => this.service.annuler(this.detail!.etat.id, motif))), (d) => (this.detail = d));
  }
}
