import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize } from 'rxjs';
import { BornesAnnee, bornesAnnee } from '../bornes-dates';
import { AnneeDto, AnneeSaisieDto, ETATS_ANNEE } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

@Component({
  selector: 'app-annees-universite',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './annees.component.html',
  styleUrls: ['../universite.scss'],
})
export class AnneesComponent implements OnInit {
  annees: AnneeDto[] = [];
  chargement = true;
  enregistrement = false;
  erreur = '';
  saisie: AnneeSaisieDto | null = null;
  readonly etats = ETATS_ANNEE;

  constructor(readonly scolarite: ScolariteService, private router: Router) {}

  ngOnInit(): void {
    this.scolarite
      .annees()
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (a) => (this.annees = a), error: (e: Error) => (this.erreur = e.message) });
  }

  get bornes(): BornesAnnee | null {
    return this.saisie && bornesAnnee(this.saisie);
  }

  nouvelle(): void {
    this.erreur = '';
    this.saisie = { libelle: '', dateDebut: '', dateFin: '' };
  }

  enregistrer(): void {
    if (!this.saisie) return;
    this.enregistrement = true;
    this.erreur = '';
    this.scolarite
      .creerAnnee(this.saisie)
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({
        next: (d) => this.router.navigate(['/universite/annees', d.annee.id]),
        error: (e: Error) => (this.erreur = e.message),
      });
  }
}
