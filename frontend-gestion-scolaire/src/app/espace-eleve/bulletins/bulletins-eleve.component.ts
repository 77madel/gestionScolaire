import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { AuthService, BulletinFamilleDto, BulletinsEcoleService, EleveService, Role, TuteurService, executer } from '@core';

/** Bulletins publiés, pour l'élève et ses parents. Le parent confirme qu'il l'a reçu et peut demander un rendez-vous. */
@Component({
  selector: 'app-bulletins-eleve',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Bulletins</h5></li></ul>
      <div class="section-body">
        @if (enfants.length > 1) {
          <select class="form-select champ-arrondi w-auto mb-3" [(ngModel)]="eleveId" (ngModelChange)="charger()" aria-label="Enfant">@for (e of enfants; track e.id) { <option [value]="e.id">{{ e.nom }}</option> }</select>
        }
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (bulletins; as bs) {
          @for (b of bs; track b.id) {
            <div class="carte-arrondie mb-3">
              <h6 class="mb-1">{{ b.periode }}, {{ b.annee }}</h6>
              @if (b.disponible) {
                <p class="mb-2">Moyenne : <strong>{{ b.moyenne | number: '1.2-2' }} sur {{ b.bareme }}</strong>@if (b.rang) {, {{ b.rang }}{{ b.rang === 1 ? 'er' : 'e' }} de la classe}.
                  @if (b.moyenneAnnuelle !== null) { Moyenne de l'année : <strong>{{ b.moyenneAnnuelle | number: '1.2-2' }}</strong>. }
                  @if (b.mention) { {{ b.mention }}. }</p>
                <small class="text-muted d-block mb-3">Publié le {{ b.publieLe | date: 'dd/MM/yyyy' }}@if (b.version > 1) {. Ce bulletin corrigé remplace le précédent}@if (b.confirmeLe) {. Vous avez confirmé sa réception le {{ b.confirmeLe | date: 'dd/MM/yyyy' }}}.</small>
                <div class="d-flex flex-wrap gap-2">
                  <button type="button" class="btn-pill btn-pill--plein" (click)="voir(b)">Voir le bulletin</button>
                  @if (parent) {
                    @if (!b.confirmeLe) { <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="confirmer(b)">Je l'ai bien reçu</button> }
                    <a class="btn-pill btn-pill--contour" routerLink="/espace-eleve/rendez-vous" [queryParams]="{ eleve: eleveId, objet: 'Parler du bulletin du ' + b.periode }">Demander un rendez-vous</a>
                  }
                </div>
              } @else if (b.montantDu !== null) {
                <p class="mb-2">Ce bulletin vous sera remis après le paiement de <strong>{{ b.montantDu | number: '1.0-0' }} F CFA</strong>. Pour demander un délai, parlez à la direction.</p>
                <a class="btn-pill btn-pill--plein" routerLink="/espace-eleve/frais">Voir les frais</a>
              } @else { <p class="mb-0">Ce bulletin n'est pas encore disponible. Contactez la direction de l'école.</p> }
            </div>
          } @empty { <div class="carte-arrondie"><p class="text-muted mb-0">Aucun bulletin publié pour le moment.</p></div> }
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class BulletinsEleveComponent implements OnInit {
  readonly parent: boolean;
  enfants: { id: string; nom: string }[] = [];
  eleveId = '';
  bulletins: BulletinFamilleDto[] | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: BulletinsEcoleService, private tuteurs: TuteurService, private eleves: EleveService, auth: AuthService) {
    this.parent = auth.sessionValue?.role === Role.PARENT;
  }

  ngOnInit(): void {
    const miens = this.parent
      ? this.tuteurs.moi().pipe(map((t) => t.map((e) => ({ id: e.eleveId, nom: e.eleveNomComplet ?? '' }))))
      : this.eleves.moi().pipe(map((e) => [{ id: e.id, nom: `${e.prenom} ${e.nom}` }]));
    miens.subscribe({
      next: (e) => {
        this.enfants = e;
        this.eleveId = e[0]?.id ?? '';
        if (this.eleveId) this.charger();
        else this.erreur = "Aucun élève n'est rattaché à ce compte.";
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  charger(): void {
    this.bulletins = null;
    this.erreur = '';
    const demande = this.eleveId;
    this.service.pourLaFamille(demande).subscribe({
      next: (b) => { if (demande === this.eleveId) this.bulletins = b; },
      error: (e: Error) => { if (demande === this.eleveId) this.erreur = e.message; },
    });
  }

  voir(b: BulletinFamilleDto): void {
    this.service.montrerALaFamille(this.eleveId, b);
  }

  confirmer(b: BulletinFamilleDto): void {
    this.occupe = true;
    executer(this.service.confirmer(this.eleveId, b.id), () => {
      this.occupe = false;
      b.confirmeLe = new Date().toISOString();
    }, () => (this.occupe = false));
  }
}
