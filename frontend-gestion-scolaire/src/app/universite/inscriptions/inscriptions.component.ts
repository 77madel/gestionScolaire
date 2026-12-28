import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EMPTY, Subject, catchError, debounceTime, filter, finalize, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { ImportClasseurComponent } from '../import-classeur.component';
import {
  AnneeDto,
  CibleImport,
  InscriptionResumeDto,
  LIBELLES_TYPE_INSCRIPTION,
  ReinscriptionDto,
  SITUATIONS,
  STATUTS_INSCRIPTION,
  StatutInscription,
  niveauxDe,
} from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { FormationDto } from '../universite.model';
import { UniversiteService } from '../universite.service';
import { PagesComponent } from '../pages.component';

/** Inscriptions de l'année choisie, et réinscription d'un étudiant connu. */
@Component({
  selector: 'app-inscriptions-universite',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, ImportClasseurComponent, PagesComponent],
  templateUrl: './inscriptions.component.html',
  styleUrls: ['../universite.scss'],
})
export class InscriptionsComponent implements OnInit {
  annee: AnneeDto | null = null;
  lignes: InscriptionResumeDto[] = [];
  total = 0;
  page = 0;
  formations: FormationDto[] = [];
  formationId = '';
  niveau: number | null = null;
  statut: StatutInscription | '' = '';
  recherche = '';
  chargement = false;
  enregistrement = false;
  erreur = '';
  saisie: ReinscriptionDto | null = null;
  importOuvert = false;
  cibleImport: CibleImport | null = null;
  readonly statuts = STATUTS_INSCRIPTION;
  readonly situations = SITUATIONS;
  readonly codes = Object.keys(STATUTS_INSCRIPTION) as StatutInscription[];
  readonly types = LIBELLES_TYPE_INSCRIPTION;

  private readonly demandes = new Subject<void>();

  constructor(readonly scolarite: ScolariteService, private universite: UniversiteService, private router: Router) {
    // Une réponse dépassée par une nouvelle recherche est ignorée.
    this.demandes
      .pipe(
        debounceTime(250),
        filter(() => !!this.annee),
        switchMap(() => {
          this.chargement = true;
          return this.scolarite
            .inscriptions(this.annee!.id, { recherche: this.recherche.trim(), formation: this.formationId, niveau: this.niveau, statut: this.statut, page: this.page })
            .pipe(
              catchError((e: Error) => {
                this.erreur = e.message;
                return EMPTY;
              }),
              finalize(() => (this.chargement = false))
            );
        }),
        takeUntilDestroyed()
      )
      .subscribe((d) => {
        this.lignes = d.lignes;
        this.total = d.total;
      });
  }

  ngOnInit(): void {
    this.universite.formations().subscribe({ next: (f) => (this.formations = f), error: (e: Error) => (this.erreur = e.message) });
  }

  niveauxDe(formationId: string): number[] {
    return niveauxDe(this.formations.find((f) => f.id === formationId)?.nombreSemestres ?? 0);
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.saisie = null;
    this.importOuvert = false;
    this.cibleImport = { type: 'inscriptions', annee: annee.id };
    this.filtrer();
  }

  /** Un filtre change la liste entière : on revient à la première page. */
  filtrer(): void {
    this.page = 0;
    this.charger();
  }

  aller(page: number): void {
    this.page = page;
    this.charger();
  }

  charger(): void {
    this.demandes.next();
  }

  ouvrirReinscription(): void {
    if (!this.annee) return;
    this.erreur = '';
    this.importOuvert = false;
    this.saisie = { matricule: '', anneeId: this.annee.id, formationId: '', niveau: 1, justification: '', equivalence: false };
  }

  reinscrire(): void {
    if (!this.saisie) return;
    this.enregistrement = true;
    this.erreur = '';
    this.scolarite
      .reinscrire(this.saisie)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: (i) => this.router.navigate(['/universite/inscriptions', i.id]),
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  exporter(): void {
    if (this.annee) this.scolarite.telechargerListe(this.annee, this.formationId || null, this.niveau);
  }
}
