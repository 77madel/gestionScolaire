import { DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable, finalize, switchMap } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { LignesHeuresComponent } from './lignes-heures.component';
import { CODES_ETAPE, ETAPES, EnseignantServiceDto, EtapeHeure, HeuresDto, dureeSeance } from './vacations.model';
import { VacationsService } from './vacations.service';

/** Contrôle des heures en deux étapes, par deux personnes (EF-ENS-05, 06). */
@Component({
  selector: 'app-heures-universite',
  imports: [DecimalPipe, FormsModule, RouterLink, ChoixAnneeComponent, LignesHeuresComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Contrôle des heures</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item"><a routerLink="/universite/vacations">Service et contrats</a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie">
          <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
            <app-choix-annee (annee)="changerAnnee($event)"></app-choix-annee>
            <select class="form-select w-auto" [(ngModel)]="enseignantId" (ngModelChange)="charger()" aria-label="Enseignant">
              <option value="">Tous les enseignants</option>
              @for (e of enseignants; track e.id) { <option [value]="e.id">{{ e.nom }}</option> }
            </select>
          </div>
          <div class="d-flex flex-wrap gap-2 mb-3">
            @for (c of codes; track c) {
              <button type="button" class="btn-pill" [class.btn-pill--plein]="c === etape" [class.btn-pill--contour]="c !== etape" (click)="choisir(c)">{{ etapes[c].libelle }} ({{ donnees?.nombres?.[c] ?? 0 }})</button>
            }
          </div>
          @if (aide) { <p class="text-muted">{{ aide }}</p> }
          @if (peutAgir && donnees?.heures?.length) {
            <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
              @if (etape === 'A_VALIDER') { <button type="button" class="btn btn-primary" [disabled]="!choix.size || envoi" (click)="valider()">Valider</button> }
              @if (etape === 'A_APPROUVER') { <button type="button" class="btn btn-primary" [disabled]="!choix.size || envoi" (click)="approuver()">Approuver</button> }
              <button type="button" class="btn btn-light" [disabled]="!choix.size || envoi" (click)="renvoyer()">Renvoyer à l'enseignant</button>
              <span class="text-muted">{{ choix.size }} séance(s), {{ total | number: '1.0-2' }} h</span>
            </div>
          }
          @if (donnees; as d) {
            <app-lignes-heures [heures]="d.heures" [choix]="peutAgir ? choix : null" (choisi)="choix = $event"></app-lignes-heures>
            @if ((d.nombres[etape] ?? 0) > d.heures.length) { <p class="text-muted mt-2 mb-0">Les {{ d.heures.length }} premières sont affichées. Choisissez un enseignant pour voir les autres.</p> }
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        </div>
      </div>
    </section>`,
  styleUrls: ['../universite.scss'],
})
export class HeuresUniversiteComponent {
  annee: AnneeDto | null = null;
  enseignants: EnseignantServiceDto[] = [];
  enseignantId = '';
  etape: EtapeHeure;
  donnees: HeuresDto | null = null;
  choix = new Set<string>();
  envoi = false;
  erreur = '';
  readonly etapes = ETAPES;
  readonly codes = CODES_ETAPE;

  constructor(private service: VacationsService, private scolarite: ScolariteService) {
    this.etape = scolarite.peut('HEURES_APPROUVER') ? 'A_APPROUVER' : 'A_VALIDER';
  }

  /** Le responsable ou la direction valide ; la direction approuve, et peut revenir sur une approbation. */
  get peutAgir(): boolean {
    if (this.annee?.etat === 'CLOTUREE') return false;
    return this.etape === 'A_VALIDER' ? this.scolarite.peut('HEURES_VALIDER') : (this.etape === 'A_APPROUVER' || this.etape === 'APPROUVEE') && this.scolarite.peut('HEURES_APPROUVER');
  }

  get aide(): string {
    if (this.etape === 'NON_DECLAREE') return "Ces séances sont passées, mais l'enseignant ne les a pas déclarées faites.";
    if (this.etape === 'A_APPROUVER') return 'La personne qui a validé une heure ne peut pas l’approuver.';
    return '';
  }

  get total(): number {
    return (this.donnees?.heures ?? []).filter((h) => this.choix.has(h.seance.id)).reduce((t, h) => t + dureeSeance(h.seance), 0);
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.service.enseignants(annee.id).subscribe({ next: (e) => (this.enseignants = e), error: () => (this.enseignants = []) });
    this.charger();
  }

  choisir(etape: EtapeHeure): void {
    this.etape = etape;
    this.charger();
  }

  charger(): void {
    if (!this.annee) return;
    this.erreur = '';
    this.donnees = null;
    this.choix = new Set();
    const etape = this.etape;
    this.service.heures(this.annee.id, etape, this.enseignantId).subscribe({
      next: (d) => {
        if (etape === this.etape) this.donnees = d;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  valider(): void {
    this.agir(this.service.valider(this.annee!.id, [...this.choix]));
  }

  approuver(): void {
    this.agir(confirmer(`Approuver ${this.choix.size} séance(s) ?`, 'Approuver', 'Ces heures pourront ensuite être payées.').pipe(switchMap(() => this.service.approuver(this.annee!.id, [...this.choix]))));
  }

  renvoyer(): void {
    this.agir(demanderTexte("Pourquoi renvoyer ces heures à l'enseignant ?", 'Renvoyer', 300).pipe(switchMap((motif) => this.service.renvoyer(this.annee!.id, [...this.choix], motif))));
  }

  private agir(action: Observable<void>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), () => this.charger());
  }
}
