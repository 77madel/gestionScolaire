import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DonneesEcoleService, FORMULAIRE, IncidentDonneesDto, aujourdhui, confirmer, executer } from '@core';
import { of, switchMap } from 'rxjs';
import { OngletsDonneesComponent } from './onglets-donnees.component';

/** Registre des fuites et pertes de données, avec la marche à suivre. */
@Component({
  selector: 'app-incidents-donnees',
  imports: [DatePipe, RouterLink, FORMULAIRE, OngletsDonneesComponent],
  template: `
    <section class="main-content">
      <app-onglets-donnees />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie mb-3">
          <h6>Si des données sont perdues, volées ou vues par quelqu'un qui ne devait pas</h6>
          <ol class="mb-0 ps-3">
            <li><strong>Arrêter la fuite.</strong> Fermez le compte concerné dans <a routerLink="/ecole/utilisateurs">Utilisateurs</a>, et ses connexions ouvertes dans <a routerLink="/ecole/sessions">Connexions</a>.</li>
            <li><strong>Noter ici</strong> ce qui s'est passé, le jour même, et prévenir l'équipe DoniSo.</li>
            <li><strong>Informer l'autorité</strong> (APDP), puis noter la date.</li>
            <li><strong>Informer les familles concernées</strong> avec des mots simples, par <a routerLink="/ecole/messages">Messages</a>, puis noter la date.</li>
          </ol>
        </div>
        <div class="carte-arrondie">
          <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0 me-auto">Registre</h6><button type="button" class="btn-pill btn-pill--plein" [hidden]="saisie" (click)="ouvrir()">Noter un incident</button></div>
          @if (saisie; as s) {
            <form id="saisie" class="border-top mt-3 pt-3" (ngSubmit)="enregistrer(s)">
              <div class="row">
                <div class="col-md-3 mb-3"><label class="form-label" for="detecte">Découvert le *</label><input id="detecte" name="detecte" type="date" class="form-control champ-arrondi" required [max]="jour" [(ngModel)]="s.detecteLe"></div>
                <div class="col-md-9 mb-3"><label class="form-label" for="concernes">Quelles données, de qui</label><input id="concernes" name="concernes" class="form-control champ-arrondi" maxlength="500" placeholder="Ex. Noms et téléphones des parents de la 7e A" [(ngModel)]="s.concernes"></div>
                <div class="col-md-6 mb-3"><label class="form-label" for="description">Ce qui s'est passé *</label><textarea id="description" name="description" class="form-control champ-arrondi" rows="3" maxlength="2000" required [(ngModel)]="s.description"></textarea></div>
                <div class="col-md-6 mb-3"><label class="form-label" for="mesures">Ce qui a été fait{{ s.closLe ? ' *' : '' }}</label><textarea id="mesures" name="mesures" class="form-control champ-arrondi" rows="3" maxlength="2000" [required]="!!s.closLe" [(ngModel)]="s.mesures"></textarea></div>
                <div class="col-md-4 mb-3"><label class="form-label" for="autorite">Autorité informée le</label><input id="autorite" name="autorite" type="date" class="form-control champ-arrondi" [min]="s.detecteLe" [max]="jour" [(ngModel)]="s.autoriteLe"></div>
                <div class="col-md-4 mb-3"><label class="form-label" for="familles">Familles informées le</label><input id="familles" name="familles" type="date" class="form-control champ-arrondi" [min]="s.detecteLe" [max]="jour" [(ngModel)]="s.famillesLe"></div>
                <div class="col-md-4 mb-3"><label class="form-label" for="clos">Terminé le</label><input id="clos" name="clos" type="date" class="form-control champ-arrondi" [min]="s.detecteLe" [max]="jour" [(ngModel)]="s.closLe"></div>
              </div>
              <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe">Enregistrer</button>
              <button type="button" class="btn-pill btn-pill--contour" (click)="saisie = null">Annuler</button>
            </form>
          }
          @for (i of incidents; track i.id) {
            <div class="border-top mt-3 pt-3">
              <div class="d-flex flex-wrap align-items-center gap-2"><strong class="me-auto">Découvert le {{ i.detecteLe | date: 'dd/MM/yyyy' }}</strong>
                @if (i.closLe) { <span class="badge-statut badge-statut--vert">Terminé le {{ i.closLe | date: 'dd/MM/yyyy' }}</span> } @else { <span class="badge-statut badge-statut--rouge">En cours</span><button type="button" class="btn-pill btn-pill--contour" (click)="ouvrir(i)">Compléter</button> }</div>
              <p class="mb-1 mt-1 texte">{{ i.description }}</p>
              @if (i.mesures) { <p class="mb-1 texte"><strong>Fait :</strong> {{ i.mesures }}</p> }
              <small class="text-muted">{{ i.concernes ? i.concernes + '. ' : '' }}Autorité : {{ i.autoriteLe ? 'informée le ' + (i.autoriteLe | date: 'dd/MM/yyyy') : 'pas encore informée' }}. Familles : {{ i.famillesLe ? 'informées le ' + (i.famillesLe | date: 'dd/MM/yyyy') : 'pas encore informées' }}.{{ i.enregistrePar ? ' Noté par ' + i.enregistrePar + '.' : '' }}</small>
            </div>
          } @empty { @if (incidents && !saisie) { <p class="text-muted mt-3 mb-0">Aucun incident noté.</p> } }
        </div>
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; overflow-wrap: anywhere; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class IncidentsDonneesComponent implements OnInit {
  readonly jour = aujourdhui();
  incidents: IncidentDonneesDto[] | null = null;
  saisie: IncidentDonneesDto | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: DonneesEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.incidents().subscribe({ next: (i) => (this.incidents = i), error: (e: Error) => (this.erreur = e.message) });
  }

  ouvrir(i?: IncidentDonneesDto): void {
    this.saisie = i ? { ...i } : { id: null, detecteLe: this.jour, description: '', concernes: null, mesures: null, autoriteLe: null, famillesLe: null, closLe: null };
    setTimeout(() => document.getElementById('saisie')?.scrollIntoView({ behavior: 'smooth', block: 'center' }));
  }

  enregistrer(s: IncidentDonneesDto): void {
    const accord = s.closLe ? confirmer('Terminer cet incident ?', 'Terminer', 'Il restera dans le registre et ne changera plus.') : of(undefined);
    executer(accord.pipe(switchMap(() => {
      this.occupe = true;
      return this.service.enregistrerIncident({ ...s, autoriteLe: s.autoriteLe || null, famillesLe: s.famillesLe || null, closLe: s.closLe || null });
    })), () => {
      this.occupe = false;
      this.saisie = null;
      this.charger();
    }, () => (this.occupe = false));
  }
}
