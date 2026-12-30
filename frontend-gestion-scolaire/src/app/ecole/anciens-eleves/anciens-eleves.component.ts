import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AncienDto, FORMULAIRE, MOTIFS_SORTIE, Page, PassageEcoleService, SITUATIONS, SituationAncien, SituationsDto, SuiviSaisieDto, aujourdhui, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

/** Ce que deviennent les anciens élèves, seulement quand ils sont d'accord. */
@Component({
  selector: 'app-anciens-eleves',
  imports: [DatePipe, FORMULAIRE, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Anciens élèves</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (bilan; as b) {
          <div class="carte-arrondie mb-3">
            <p class="mb-2">{{ b.anciens }} ancien{{ b.anciens > 1 ? 's' : '' }} élève{{ b.anciens > 1 ? 's' : '' }}, {{ b.suivis }} d'accord pour être suivi{{ b.suivis > 1 ? 's' : '' }}.</p>
            <div class="d-flex flex-wrap gap-2">@for (s of situations; track s) { @if (b.situations[s]; as n) { <span class="badge-statut badge-statut--bleu">{{ libelles[s] }} : {{ n }}</span> } }</div>
          </div>
        }
        <div class="carte-arrondie">
          <form class="d-flex flex-wrap gap-2 mb-3" (ngSubmit)="charger(0)"><input class="form-control champ-arrondi w-auto" type="search" name="q" placeholder="Nom ou matricule" aria-label="Chercher un ancien élève" [(ngModel)]="q"><button type="submit" class="btn-pill btn-pill--contour">Chercher</button></form>
          @if (page; as p) {
            @for (a of p.content; track a.eleveId) {
              <div class="border-top py-3">
                <div class="d-flex flex-wrap gap-2 align-items-start">
                  <div class="me-auto"><strong>{{ a.eleve }}</strong><span class="text-muted ms-2">{{ a.matricule }}</span>
                    <small class="d-block text-muted">@if (a.derniereClasse) { {{ a.derniereClasse }}, {{ a.derniereAnnee }}. }{{ motifs[a.motif] }}, le {{ a.sortiLe | date: 'dd/MM/yyyy' }}</small>
                    @if (a.situation) { <span class="d-block">{{ libelles[a.situation] }}@if (a.details) { : {{ a.details }}}. @if (a.telephone) { Tél. {{ a.telephone }}. }@if (a.email) { {{ a.email }}. }</span><small class="text-muted">Accord donné par {{ a.accordPar }} le {{ a.accordLe | date: 'dd/MM/yyyy' }}. Mis à jour le {{ a.majLe | date: 'dd/MM/yyyy' }}.</small> }</div>
                  <button type="button" class="btn-pill btn-pill--contour" (click)="ecrire(a)">{{ a.accordLe ? 'Mettre à jour' : 'Noter son accord' }}</button>
                  @if (a.accordLe) { <button type="button" class="btn-pill btn-pill--contour" (click)="effacer(a)">Accord retiré</button> }
                </div>
                @if (ouvert === a.eleveId) {
                  <form class="row g-3 mt-1" (ngSubmit)="enregistrer(a)">
                    <div class="col-md-4"><label class="form-label" for="par">Accord donné par *</label><input id="par" name="par" class="form-control champ-arrondi" required maxlength="150" [(ngModel)]="s.accordPar"><small class="text-muted">L'ancien élève, ou un parent s'il est mineur.</small></div>
                    <div class="col-md-3"><label class="form-label" for="le">Le *</label><input id="le" name="le" type="date" class="form-control champ-arrondi" required [max]="jour" [(ngModel)]="s.accordLe"></div>
                    <div class="col-md-5"><label class="form-label" for="situation">Situation *</label><select id="situation" name="situation" class="form-select champ-arrondi" required [(ngModel)]="s.situation">@for (x of situations; track x) { <option [value]="x">{{ libelles[x] }}</option> }</select></div>
                    <div class="col-md-5"><label class="form-label" for="details">Où, ou quoi</label><input id="details" name="details" class="form-control champ-arrondi" maxlength="255" placeholder="Lycée, université, métier" [(ngModel)]="s.details"></div>
                    <div class="col-md-3"><label class="form-label" for="tel">Téléphone</label><input id="tel" name="tel" type="tel" class="form-control champ-arrondi" maxlength="30" [(ngModel)]="s.telephone"></div>
                    <div class="col-md-4"><label class="form-label" for="mail">E-mail</label><input id="mail" name="mail" type="email" email class="form-control champ-arrondi" maxlength="150" [(ngModel)]="s.email"></div>
                    <div class="col-12"><button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe">Enregistrer</button><button type="button" class="btn-pill btn-pill--contour" (click)="ouvert = ''">Annuler</button></div>
                  </form>
                }
              </div>
            } @empty { <p class="text-muted mb-0">{{ cherche ? 'Aucun ancien élève à ce nom.' : "Aucun élève n'a encore quitté l'école." }}</p> }
            @if (p.totalPages > 1) {
              <div class="d-flex align-items-center gap-2 mt-3"><button type="button" class="btn-pill btn-pill--contour" [disabled]="p.first" (click)="charger(p.number - 1)">Précédent</button><span>Page {{ p.number + 1 }} sur {{ p.totalPages }}</span><button type="button" class="btn-pill btn-pill--contour" [disabled]="p.last" (click)="charger(p.number + 1)">Suivant</button></div>
            }
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class AnciensElevesComponent implements OnInit {
  readonly libelles = SITUATIONS;
  readonly situations = Object.keys(SITUATIONS) as SituationAncien[];
  readonly motifs = MOTIFS_SORTIE;
  readonly jour = aujourdhui();
  page: Page<AncienDto> | null = null;
  bilan: SituationsDto | null = null;
  q = '';
  cherche = '';
  ouvert = '';
  s: SuiviSaisieDto = { accordLe: aujourdhui(), accordPar: '', situation: 'ETUDES', details: null, telephone: null, email: null };
  occupe = false;
  erreur = '';

  constructor(private service: PassageEcoleService) {}

  ngOnInit(): void {
    this.charger(0);
  }

  charger(page: number): void {
    this.cherche = this.q;
    this.service.anciens(this.q, page).subscribe({ next: (p) => (this.page = p), error: (e: Error) => (this.erreur = e.message) });
    this.service.situations().subscribe({ next: (b) => (this.bilan = b), error: () => undefined });
  }

  ecrire(a: AncienDto): void {
    this.ouvert = this.ouvert === a.eleveId ? '' : a.eleveId;
    this.s = { accordLe: a.accordLe ?? aujourdhui(), accordPar: a.accordPar ?? '', situation: a.situation ?? 'ETUDES', details: a.details, telephone: a.telephone, email: a.email };
  }

  enregistrer(a: AncienDto): void {
    this.occupe = true;
    executer(this.service.suivre(a.eleveId, { ...this.s, email: this.s.email || null }), () => {
      this.occupe = false;
      this.ouvert = '';
      Swal.fire({ icon: 'success', title: 'Enregistré', timer: 1300, showConfirmButton: false });
      this.charger(this.page?.number ?? 0);
    }, () => (this.occupe = false));
  }

  effacer(a: AncienDto): void {
    confirmer(`Effacer le suivi de ${a.eleve} ?`, 'Effacer', 'Sa situation, son téléphone et son e-mail notés ici seront perdus.').subscribe(() => executer(this.service.effacer(a.eleveId), () => this.charger(this.page?.number ?? 0)));
  }
}
