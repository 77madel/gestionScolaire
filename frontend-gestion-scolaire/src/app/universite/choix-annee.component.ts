import { Component, EventEmitter, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AnneeDto, ETATS_ANNEE } from './scolarite.model';
import { ScolariteService } from './scolarite.service';

/** Dernière année choisie, gardée d'un écran à l'autre pendant la session. */
let derniereAnneeId = '';

/** Choix de l'année de travail : la dernière choisie, sinon l'année courante, sinon une année ouverte. */
@Component({
  selector: 'app-choix-annee',
  imports: [FormsModule, RouterLink],
  template: `
    @if (annees.length) {
      <select class="form-select w-auto" [ngModel]="anneeId" (ngModelChange)="choisir($event)" aria-label="Année académique">
        @for (a of annees; track a.id) { <option [value]="a.id">{{ a.libelle }} ({{ etats[a.etat].libelle }})</option> }
      </select>
    } @else if (erreur) {
      <span class="text-danger">{{ erreur }}</span>
    } @else if (charge) {
      <span>Créez d'abord une <a routerLink="/universite/annees">année académique</a>.</span>
    }
  `,
})
export class ChoixAnneeComponent implements OnInit {
  @Output() readonly annee = new EventEmitter<AnneeDto>();
  annees: AnneeDto[] = [];
  anneeId = '';
  charge = false;
  erreur = '';
  readonly etats = ETATS_ANNEE;

  constructor(private scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.scolarite.annees().subscribe({
      next: (annees) => {
        this.annees = annees;
        this.charge = true;
        const choix = annees.find((a) => a.id === derniereAnneeId) ?? annees.find((a) => a.courante)
          ?? annees.find((a) => a.etat === 'OUVERTE') ?? annees[0];
        if (choix) this.choisir(choix.id);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  choisir(id: string): void {
    const annee = this.annees.find((a) => a.id === id);
    if (annee) {
      derniereAnneeId = id;
      this.anneeId = id;
      this.annee.emit(annee);
    }
  }
}
