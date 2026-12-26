import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Subject, catchError, debounceTime, of, startWith, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { CatalogueDto, GENRES_OUVRAGE, GenreOuvrage, OuvrageDto, disponibilite, reservable } from './bibliotheque.model';
import { BibliothequeService } from './bibliotheque.service';

/** Recherche dans le catalogue, pour la bibliothèque et pour ses lecteurs (EF-BIB-01). */
@Component({
  selector: 'app-liste-ouvrages',
  imports: [FormsModule, RouterLink, FeatherModule],
  templateUrl: './liste-ouvrages.component.html',
  styleUrls: ['../universite.scss'],
})
export class ListeOuvragesComponent implements OnInit {
  /** La bibliothèque ouvre la fiche d'un ouvrage ; un lecteur le réserve. */
  @Input() gestion = false;
  @Input() lecteur = false;
  /** Ouvrages que le lecteur a déjà, ou a déjà réservés. */
  @Input() dejaPris: string[] = [];
  @Output() reserver = new EventEmitter<OuvrageDto>();

  catalogue: CatalogueDto | null = null;
  texte = '';
  genre: GenreOuvrage | '' = '';
  archives = false;
  page = 0;
  ouvert: string | null = null;
  erreur = '';
  readonly genres = Object.entries(GENRES_OUVRAGE) as [GenreOuvrage, string][];
  readonly nomGenre = GENRES_OUVRAGE;
  readonly disponibilite = disponibilite;
  readonly reservable = reservable;
  private readonly demandes = new Subject<void>();

  constructor(readonly service: BibliothequeService) {
    this.demandes.pipe(startWith(undefined), debounceTime(250), switchMap(() => this.service.chercher(this.texte.trim(), this.genre, this.archives, this.page).pipe(
      catchError((e: Error) => {
        this.erreur = e.message;
        return of(null);
      }))), takeUntilDestroyed()).subscribe((c) => {
        if (c) {
          this.catalogue = c;
          this.erreur = '';
        }
      });
  }

  ngOnInit(): void {
    this.recharger();
  }

  chercher(): void {
    this.page = 0;
    this.demandes.next();
  }

  recharger(): void {
    this.demandes.next();
  }

  aller(pas: number): void {
    this.page += pas;
    this.demandes.next();
  }

  get pages(): number {
    return this.catalogue ? Math.max(1, Math.ceil(this.catalogue.total / this.catalogue.parPage)) : 1;
  }
}
