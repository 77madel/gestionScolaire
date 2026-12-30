import { DatePipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FicheGardee, InscriptionsHorsLigneService, confirmer, executer } from '@core';
import { HorsConnexionService } from '../../../core/service/hors-connexion.service';
import { DoublonsComponent } from '../../partage/doublons.component';

/** Inscriptions saisies sans internet : celles qui attendent le réseau, un choix ou une correction. */
@Component({
  selector: 'app-fiches-gardees',
  imports: [DatePipe, FormsModule, RouterLink, DoublonsComponent],
  styleUrls: ['../../_ui-ecole.scss'],
  template: `
    @if (lien && reseau.coupe()) {
      <div class="alert alert-info d-flex flex-wrap align-items-center gap-2"><span class="me-auto">Pas de connexion : vous pouvez quand même inscrire un nouvel élève.</span>
        <a routerLink="/ecole/inscriptions/sans-internet" class="btn-pill btn-pill--plein">Inscrire sans internet</a></div>
    }
    @for (f of fiches; track f.id) {
      @if (f.doublons.length) {
        <div class="carte-arrondie mb-3">
          <h6>{{ f.fiche.prenom }} {{ f.fiche.nom }}, {{ f.classe.nom }} : est-ce un nouvel élève ?</h6>
          <app-doublons [doublons]="f.doublons"></app-doublons>
          <div class="d-flex flex-wrap gap-2">
            @for (d of f.doublons; track d.id) { <button type="button" class="btn-pill btn-pill--contour" (click)="trancher(f, d.id)">C'est {{ d.prenom }} {{ d.nom }}, {{ d.matricule }}</button> }
            <button type="button" class="btn-pill btn-pill--plein" (click)="trancher(f, null)">C'est un nouvel élève</button>
            <button type="button" class="btn-pill btn-pill--contour" (click)="retirer(f)">Abandonner</button>
          </div>
        </div>
      } @else if (f.refus) {
        <div class="alert alert-warning d-flex flex-wrap align-items-center gap-2"><span class="me-auto">L'inscription de {{ f.fiche.prenom }} {{ f.fiche.nom }} n'a pas été acceptée. {{ f.refus }}</span>
          <button type="button" class="btn-pill btn-pill--plein" (click)="service.reessayer(f)">Réessayer</button><button type="button" class="btn-pill btn-pill--contour" (click)="retirer(f)">Abandonner</button></div>
      } @else {
        <div class="alert alert-info">L'inscription de {{ f.fiche.prenom }} {{ f.fiche.nom }} en {{ f.classe.nom }}, saisie le {{ f.saisiLe | date: 'dd/MM à HH:mm' }}, est gardée sur cet appareil. L'envoi se fera dès que la connexion revient.</div>
      }
    }`,
})
export class FichesGardeesComponent implements OnInit {
  readonly lien = !window.location.hash.includes('sans-internet');
  fiches: FicheGardee[] = [];
  private readonly fin = inject(DestroyRef);

  constructor(readonly service: InscriptionsHorsLigneService, readonly reseau: HorsConnexionService) {}

  ngOnInit(): void {
    this.service.change$.pipe(takeUntilDestroyed(this.fin)).subscribe(() => (this.fiches = this.service.enAttente));
    this.fiches = this.service.enAttente;
    this.service.envoyer();
  }

  trancher(f: FicheGardee, eleveId: string | null): void {
    executer(this.service.trancher(f, eleveId), () => (this.fiches = this.service.enAttente), () => (this.fiches = this.service.enAttente));
  }

  retirer(f: FicheGardee): void {
    confirmer('Abandonner cette inscription ?', 'Abandonner', 'La fiche sera effacée de cet appareil.').subscribe(() => this.service.retirer(f));
  }
}
