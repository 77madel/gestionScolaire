import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { CoursCahierDto, FORMULAIRE, LeconSaisieDto, VieScolaireService, aujourdhui, confirmer, decalerJour, executer } from '@core';

/** L'enseignant remplit son cahier de textes, cours par cours, semaine après semaine. */
@Component({
  selector: 'app-mon-cahier',
  imports: [DatePipe, FORMULAIRE, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Cahier de textes</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/espace-enseignant/tableau-de-bord"><i class="fas fa-home font-17"></i></a></li>
      </ul>
      <div class="section-body">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
          <button type="button" class="btn-pill btn-pill--contour" (click)="aller(-7)">Semaine d'avant</button>
          <strong>Du {{ du | date: 'd MMMM' }} au {{ au | date: 'd MMMM' }}</strong>
          @if (au < jour) { <button type="button" class="btn-pill btn-pill--contour" (click)="aller(7)">Semaine d'après</button> }
        </div>
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (cours) {
          @for (c of cours; track c.date + c.classeId + c.matiereId) {
            <div class="carte-arrondie mb-3">
              <div class="d-flex flex-wrap align-items-center gap-2">
                <div class="me-auto"><strong>{{ c.classe }}, {{ c.matiere }}</strong><small class="d-block text-muted">{{ c.date | date: 'EEEE d MMMM' }}</small></div>
                @if (!c.lecon) { <span class="badge-statut badge-statut--orange">À remplir</span> }
                @if (enCours !== c) { <button type="button" class="btn-pill" [class.btn-pill--plein]="!c.lecon" [class.btn-pill--contour]="c.lecon" (click)="ouvrir(c)">{{ c.lecon ? 'Modifier' : 'Remplir' }}</button> }
              </div>
              @if (enCours === c) {
                <form class="mt-3" (ngSubmit)="enregistrer()">
                  <label class="form-label" for="contenu">Leçon faite *</label><textarea id="contenu" name="contenu" class="form-control champ-arrondi mb-3" rows="3" required maxlength="4000" [(ngModel)]="l.contenu"></textarea>
                  <div class="row">
                    <div class="col-md-8 mb-3"><label class="form-label" for="devoirs">Devoirs à la maison</label><textarea id="devoirs" name="devoirs" class="form-control champ-arrondi" rows="2" maxlength="2000" [(ngModel)]="l.devoirs"></textarea></div>
                    <div class="col-md-4 mb-3"><label class="form-label" for="pour">À rendre le</label><input id="pour" name="pour" type="date" class="form-control champ-arrondi" [min]="c.date" [(ngModel)]="l.devoirsPourLe"></div>
                  </div>
                  <label class="form-label" for="avancement">Part du programme déjà faite (%)</label>
                  <input id="avancement" name="avancement" type="number" min="0" max="100" step="1" class="form-control champ-arrondi" style="max-width: 120px" [(ngModel)]="l.avancement">
                  <small class="d-block text-muted mb-3">Facultatif.@if (c.dernier !== null) { Dernière valeur notée : {{ c.dernier }} %.}</small>
                  <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour me-2" (click)="enCours = null">Annuler</button>
                  @if (c.lecon) { <button type="button" class="btn-pill btn-pill--contour" (click)="effacer(c.lecon.id)">Effacer</button> }
                </form>
              } @else if (c.lecon; as x) {
                <p class="mt-2 mb-1 texte">{{ x.contenu }}</p>
                @if (x.devoirs) { <p class="text-muted small mb-0 texte">Devoirs{{ x.devoirsPourLe ? ' pour le ' : '' }}{{ x.devoirsPourLe | date: 'dd/MM/yyyy' }} : {{ x.devoirs }}</p> }
              }
            </div>
          } @empty { <div class="carte-arrondie"><p class="text-muted mb-0">Aucun cours cette semaine.</p></div> }
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class MonCahierComponent implements OnInit {
  readonly jour = aujourdhui();
  au = this.jour;
  cours: CoursCahierDto[] | null = null;
  enCours: CoursCahierDto | null = null;
  l: LeconSaisieDto = { classeId: '', matiereId: '', date: '', contenu: '', devoirs: null, devoirsPourLe: null, avancement: null };
  occupe = false;
  erreur = '';

  constructor(private service: VieScolaireService) {}

  ngOnInit(): void {
    this.charger();
  }

  get du(): string {
    return decalerJour(this.au, -6);
  }

  aller(jours: number): void {
    const au = decalerJour(this.au, jours);
    this.au = au > this.jour ? this.jour : au;
    this.charger();
  }

  charger(): void {
    const demande = this.au;
    this.enCours = null;
    this.erreur = '';
    this.service.monCahier(this.du, demande).subscribe({ next: (c) => { if (demande === this.au) this.cours = c; }, error: (e: Error) => (this.erreur = e.message) });
  }

  ouvrir(c: CoursCahierDto): void {
    this.enCours = c;
    this.l = {
      classeId: c.classeId, matiereId: c.matiereId, date: c.date, contenu: c.lecon?.contenu ?? '', devoirs: c.lecon?.devoirs ?? null, devoirsPourLe: c.lecon?.devoirsPourLe ?? null, avancement: c.lecon ? c.lecon.avancement : c.dernier,
    };
  }

  enregistrer(): void {
    this.occupe = true;
    executer(this.service.ecrire({ ...this.l, devoirs: this.l.devoirs?.trim() || null, devoirsPourLe: this.l.devoirsPourLe || null }), () => {
      this.occupe = false;
      this.charger();
    }, () => (this.occupe = false));
  }

  effacer(id: string): void {
    executer(confirmer('Effacer cette leçon ?', 'Effacer').pipe(switchMap(() => this.service.effacerLecon(id))), () => this.charger());
  }
}
