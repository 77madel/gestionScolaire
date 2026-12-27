import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subject, catchError, of, switchMap } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { telecharger } from '../telechargement';
import { FiltreJournal, JournalDto, lisible } from './securite.model';
import { SecuriteService } from './securite.service';

/** Qui a fait quoi, quand et d'où. Le journal se lit et s'exporte, il ne se modifie pas. */
@Component({
  selector: 'app-journal',
  imports: [DatePipe, FormsModule, RouterLink],
  templateUrl: './journal.component.html',
  styleUrls: ['../universite.scss'],
})
export class JournalComponent implements OnInit {
  readonly lisible = lisible;
  readonly maximum = aujourdHui();
  filtre: FiltreJournal = { du: decaler(aujourdHui(), { jours: -7 }), au: aujourdHui(), action: '', recherche: '' };
  /** Filtre des lignes affichées : la page suivante et l'export le suivent, même si la saisie a changé depuis. */
  applique: FiltreJournal = { ...this.filtre };
  actions: string[] = [];
  journal: JournalDto | null = null;
  erreur = '';
  private readonly demandes = new Subject<number>();

  constructor(private service: SecuriteService) {
    this.demandes.pipe(
      switchMap((page) => this.service.journal(this.applique, page).pipe(catchError((e: Error) => of(e))))
    ).subscribe((r) => {
      this.erreur = r instanceof Error ? r.message : '';
      this.journal = r instanceof Error ? null : r;
    });
  }

  ngOnInit(): void {
    this.service.actions().subscribe({
      next: (a) => (this.actions = a.sort((x, y) => lisible(x).localeCompare(lisible(y), 'fr'))),
      error: () => undefined,
    });
    this.demandes.next(0);
  }

  chercher(): void {
    this.applique = { ...this.filtre };
    this.demandes.next(0);
  }

  aller(page: number): void {
    this.demandes.next(page);
  }

  exporter(): void {
    telecharger(this.service.exporter(this.applique), `journal-${this.applique.du}-${this.applique.au}.xlsx`);
  }
}
