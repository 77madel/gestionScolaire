import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, switchMap } from 'rxjs';
import {
  AnneeScolaireService, AnnonceEcoleDto, AnnonceSaisieDto, CYCLES, ClasseDto, ClasseService, EstimationMessagesDto, FORMULAIRE, LIBELLES_CYCLE, MessagesEcoleService, NiveauDto, NiveauService, STATUTS_MESSAGE,
  StatutMessageFamille, executer, nombreDeSms,
} from '@core';
import Swal from 'sweetalert2';
import { EstimationMessagesComponent } from './estimation.component';
import { OngletsMessagesComponent } from './onglets-messages.component';

/** Écrire à toute l'école, un cycle, un niveau, une classe ou au personnel ; le nombre et le coût se lisent avant l'envoi. */
@Component({
  selector: 'app-annonces-ecole',
  imports: [FORMULAIRE, DatePipe, DecimalPipe, RouterLink, OngletsMessagesComponent, EstimationMessagesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Messages</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Annonces</li>
      </ul>
      <div class="section-body">
        <app-onglets-messages />
        <div class="row">
          <div class="col-lg-6 mb-3">
            <form class="carte-arrondie" (ngSubmit)="verifier()">
              <h6>Nouvelle annonce</h6>
              <div class="row g-3">
                <div class="col-sm-6">
                  <label class="form-label" for="portee">À qui</label>
                  <select id="portee" class="form-select champ-arrondi" name="portee" [(ngModel)]="a.portee" (ngModelChange)="viser()">
                    <option value="ETABLISSEMENT">Tous les parents</option>
                    @if (cycles.length > 1) { <option value="CYCLE">Les parents d'un cycle</option> }
                    <option value="NIVEAU">Les parents d'un niveau</option>
                    <option value="CLASSE">Les parents d'une classe</option>
                    <option value="PERSONNEL">Le personnel</option>
                  </select>
                </div>
                @switch (a.portee) {
                  @case ('CYCLE') {
                    <div class="col-sm-6"><label class="form-label" for="cycle">Cycle</label>
                      <select id="cycle" required class="form-select champ-arrondi" name="cycle" [(ngModel)]="a.cycle" (ngModelChange)="estimation = null">@for (c of cycles; track c) { <option [value]="c">{{ nomsCycle[c] }}</option> }</select></div>
                  }
                  @case ('NIVEAU') {
                    <div class="col-sm-6"><label class="form-label" for="niveau">Niveau</label>
                      <select id="niveau" required class="form-select champ-arrondi" name="niveau" [(ngModel)]="a.cibleId" (ngModelChange)="estimation = null">@for (n of niveaux; track n.id) { <option [value]="n.id">{{ n.libelle }}</option> }</select></div>
                  }
                  @case ('CLASSE') {
                    <div class="col-sm-6"><label class="form-label" for="classe">Classe</label>
                      <select id="classe" required class="form-select champ-arrondi" name="classe" [(ngModel)]="a.cibleId" (ngModelChange)="estimation = null">@for (c of classes; track c.id) { <option [value]="c.id">{{ c.nom }}</option> }</select></div>
                  }
                }
                <div class="col-12"><label class="form-label" for="titre">Titre</label>
                  <input id="titre" class="form-control champ-arrondi" name="titre" required maxlength="100" [(ngModel)]="a.titre" placeholder="Réunion de rentrée"></div>
                <div class="col-12"><label class="form-label" for="texte">Message</label>
                  <textarea id="texte" class="form-control champ-arrondi" style="height: auto" rows="4" name="texte" required maxlength="480" [(ngModel)]="a.message" (ngModelChange)="estimation = null"></textarea>
                  <small class="text-muted">{{ a.message.length }}/480 caractères@if (a.portee !== 'PERSONNEL') {, {{ sms }} SMS par famille. Un message court coûte moins cher.}</small></div>
              </div>
              @if (estimation; as e) {
                <div class="bloc-estimation mt-3">
                  <app-estimation-messages [e]="e" [personnel]="a.portee === 'PERSONNEL'" />
                </div>
                <div class="d-flex flex-wrap gap-2 mt-3">
                  <button type="button" class="btn-pill btn-pill--plein" [disabled]="occupe || !e.destinataires" (click)="envoyer(e)">Envoyer maintenant</button>
                  <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe" (click)="estimation = null">Modifier</button>
                </div>
              } @else {
                <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe">Voir le nombre et le coût</button>
              }
            </form>
          </div>
          <div class="col-lg-6 mb-3">
            <div class="carte-arrondie">
              <h6>Annonces envoyées</h6>
              @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
              @for (x of annonces; track x.id) {
                <div class="py-2 border-bottom">
                  <div class="d-flex flex-wrap justify-content-between gap-2"><strong>{{ x.titre || 'Annonce' }}</strong><small class="text-muted">{{ x.le | date: "dd/MM/yyyy 'à' HH:mm" }}</small></div>
                  <span class="d-block texte">{{ x.message }}</span>
                  <small class="text-muted d-block">{{ cible(x) }}, {{ x.destinataires }} destinataire{{ x.destinataires > 1 ? 's' : '' }}@if (x.cout) {, environ {{ x.cout | number }} F CFA}@if (x.expediteur) {, par {{ x.expediteur }}}</small>
                  <div class="d-flex flex-wrap gap-1 mt-1">
                    @for (s of suivis(x); track s.statut) { <span class="badge-statut badge-statut--{{ statuts[s.statut].couleur }}">{{ statuts[s.statut].libelle }} : {{ s.nombre }}</span> }
                    <a class="small ms-1" routerLink="/ecole/messages/historique" [queryParams]="{ annonce: x.id }">Voir le détail</a>
                  </div>
                </div>
              } @empty { @if (annonces) { <p class="text-muted mb-0">Aucune annonce pour l'instant.</p> } }
              @if (suite) { <button type="button" class="btn-pill btn-pill--contour mt-3" (click)="plus()">Voir les plus anciennes</button> }
            </div>
          </div>
        </div>
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; overflow-wrap: anywhere; } .bloc-estimation { border: 1px solid var(--ui-border, #dee2e6); border-radius: 12px; padding: 12px 16px; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class AnnoncesEcoleComponent implements OnInit {
  readonly nomsCycle = LIBELLES_CYCLE;
  readonly statuts = STATUTS_MESSAGE;
  a: AnnonceSaisieDto = AnnoncesEcoleComponent.vide();
  niveaux: NiveauDto[] = [];
  classes: ClasseDto[] = [];
  cycles = CYCLES;
  estimation: EstimationMessagesDto | null = null;
  annonces: AnnonceEcoleDto[] | null = null;
  suite = false;
  erreur = '';
  occupe = false;
  private page = 0;

  constructor(private service: MessagesEcoleService, private annees: AnneeScolaireService, private classesService: ClasseService, private niveauxService: NiveauService) {}

  private static vide(): AnnonceSaisieDto {
    return { portee: 'ETABLISSEMENT', cibleId: null, cycle: null, titre: '', message: '', confirme: false };
  }

  ngOnInit(): void {
    this.plus();
    forkJoin({ niveaux: this.niveauxService.findAll(), classes: this.annees.findActive().pipe(switchMap((x) => this.classesService.findByAnneeScolaire(x.id, { size: 200 }))) }).subscribe({
      next: ({ niveaux, classes }) => {
        this.classes = classes.content.sort((x, y) => x.nom.localeCompare(y.nom, 'fr', { numeric: true }));
        this.niveaux = niveaux;
        this.cycles = CYCLES.filter((c) => niveaux.some((n) => n.cycle === c));
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get sms(): number {
    return nombreDeSms('École : '.padEnd(30) + this.a.message);
  }

  viser(): void {
    this.a.cibleId = this.a.cycle = null;
    this.estimation = null;
  }

  verifier(): void {
    this.occupe = true;
    executer(this.service.estimer(this.a), (e) => {
      this.estimation = e;
      this.occupe = false;
    }, () => (this.occupe = false));
  }

  envoyer(e: EstimationMessagesDto): void {
    this.occupe = true;
    executer(this.service.annoncer({ ...this.a, confirme: true }), () => {
      this.occupe = false;
      this.a = AnnoncesEcoleComponent.vide();
      this.estimation = null;
      this.annonces = null;
      this.page = 0;
      this.plus();
      Swal.fire({ icon: 'success', title: 'Annonce envoyée', text: e.destinataires > 1 ? `${e.destinataires} destinataires.` : '', timer: 2000, showConfirmButton: false });
    }, () => (this.occupe = false));
  }

  plus(): void {
    this.service.annonces(this.page++).subscribe({
      next: (p) => {
        this.annonces = [...(this.annonces ?? []), ...p.content];
        this.suite = !p.last;
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  cible(x: AnnonceEcoleDto): string {
    switch (x.portee) {
      case 'ETABLISSEMENT': return 'Tous les parents';
      case 'PERSONNEL': return 'Le personnel';
      case 'CYCLE': return x.cible ? LIBELLES_CYCLE[x.cible as keyof typeof LIBELLES_CYCLE] : 'Un cycle';
      default: return `Parents, ${x.cible ?? ''}`;
    }
  }

  suivis(x: AnnonceEcoleDto): { statut: StatutMessageFamille; nombre: number }[] {
    return (Object.entries(x.suivi) as [StatutMessageFamille, number][]).map(([statut, nombre]) => ({ statut, nombre }));
  }
}
