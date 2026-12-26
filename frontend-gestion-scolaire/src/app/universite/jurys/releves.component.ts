import { DecimalPipe } from '@angular/common';
import { Component, Input, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { telecharger } from '../telechargement';
import { DECISIONS, LignePvDto } from './jurys.model';
import { JurysService } from './jurys.service';

/** Relevés de notes des étudiants d'un procès-verbal publié : tous, ou un seul (EF-DIP-01). */
@Component({
  selector: 'app-releves',
  imports: [DecimalPipe, FormsModule, FeatherModule],
  template: `
    @if (erreur) { <div class="alert alert-danger mt-3">{{ erreur }}</div> }
    <div class="d-flex flex-wrap align-items-center gap-2 mt-3">
      <select class="form-select w-auto" [(ngModel)]="annee" aria-label="Relevé"><option [ngValue]="false">Relevé du semestre {{ semestre }}</option><option [ngValue]="true">Relevé de l'année entière</option></select>
      <button type="button" class="btn-pill btn-pill--plein" [disabled]="!lignes.length" (click)="imprimer()"><i-feather name="printer" class="icon-16"></i-feather> Tous les étudiants</button>
      <input class="form-control w-auto" [(ngModel)]="recherche" placeholder="Nom ou matricule" aria-label="Rechercher">
    </div>
    <ul class="liste-taches liste-rejets">
      @for (l of affichees; track l.inscriptionId) {
        <li><span>{{ l.nom }} {{ l.prenom }} <small class="text-muted">{{ l.matricule }}, moyenne {{ l.resultat.moyenne | number: '1.2-2' }}, {{ decisions[l.decision].libelle.toLowerCase() }}</small></span>
          <button type="button" class="btn-pill btn-pill--contour" (click)="imprimer(l)"><i-feather name="printer" class="icon-16"></i-feather> Relevé</button></li>
      }
    </ul>
  `,
  styleUrls: ['../universite.scss'],
})
export class RelevesComponent implements OnInit {
  @Input({ required: true }) pvId!: string;
  @Input({ required: true }) semestre!: number;
  lignes: LignePvDto[] = [];
  recherche = '';
  annee = false;
  erreur = '';
  readonly decisions = DECISIONS;

  constructor(private service: JurysService) {}

  ngOnInit(): void {
    this.service.pv(this.pvId).subscribe({ next: (pv) => (this.lignes = pv.lignes), error: (e: Error) => (this.erreur = e.message) });
  }

  get affichees(): LignePvDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return this.lignes.filter((l) => `${l.nom} ${l.prenom} ${l.nom} ${l.matricule}`.toLowerCase().includes(mot));
  }

  imprimer(l?: LignePvDto): void {
    telecharger(this.service.releves(this.pvId, this.annee, l ? [l.inscriptionId] : []), l ? `releve-${l.matricule}.pdf` : `releves-${this.annee ? 'annee' : 'S' + this.semestre}.pdf`);
  }
}
