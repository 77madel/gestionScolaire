import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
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

/** Inscriptions de l'année choisie, et réinscription d'un étudiant connu. */
@Component({
  selector: 'app-inscriptions-universite',
  imports: [DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, ImportClasseurComponent],
  templateUrl: './inscriptions.component.html',
  styleUrls: ['../universite.scss'],
})
export class InscriptionsComponent implements OnInit {
  annee: AnneeDto | null = null;
  inscriptions: InscriptionResumeDto[] = [];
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

  constructor(readonly scolarite: ScolariteService, private universite: UniversiteService, private router: Router) {}

  ngOnInit(): void {
    this.universite.formations().subscribe({ next: (f) => (this.formations = f), error: (e: Error) => (this.erreur = e.message) });
  }

  get lignes(): InscriptionResumeDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return this.inscriptions.filter(
      (i) =>
        (!this.formationId || i.formationId === this.formationId) &&
        (!this.niveau || i.niveau === this.niveau) &&
        (!this.statut || i.statut === this.statut) &&
        `${i.nom} ${i.prenom} ${i.nom} ${i.matricule}`.toLowerCase().includes(mot)
    );
  }

  niveauxDe(formationId: string): number[] {
    return niveauxDe(this.formations.find((f) => f.id === formationId)?.nombreSemestres ?? 0);
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.saisie = null;
    this.importOuvert = false;
    this.cibleImport = { type: 'inscriptions', annee: annee.id };
    this.charger();
  }

  charger(): void {
    if (!this.annee) return;
    this.chargement = true;
    this.scolarite
      .inscriptions(this.annee.id)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (i) => (this.inscriptions = i), error: (e: Error) => (this.erreur = e.message) });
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
