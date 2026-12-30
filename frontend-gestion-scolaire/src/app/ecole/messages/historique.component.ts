import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import {
  CANAUX_MESSAGE, CanalMessageFamille, DroitsEcoleService, FORMULAIRE, MessageFamilleDto, MessagesEcoleService, NumeroAVerifierDto, Page, STATUTS_MESSAGE, StatutMessageFamille, TYPES_MESSAGE, TypeMessageFamille, confirmer, executer,
} from '@core';
import { OngletsMessagesComponent } from './onglets-messages.component';

/** Chaque message avec sa preuve d'envoi, et les numéros à corriger avec les familles. */
@Component({
  selector: 'app-historique-messages',
  imports: [FORMULAIRE, DatePipe, DecimalPipe, RouterLink, OngletsMessagesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Messages</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Messages envoyés</li>
      </ul>
      <div class="section-body">
        <app-onglets-messages />
        @if (numeros.length) {
          <div class="carte-arrondie mb-3">
            <h6>Numéros à vérifier <span class="pastille-compte">{{ numeros.length }}</span></h6>
            <p class="text-muted small">Les SMS n'arrivent plus à ces parents. Demandez-leur leur nouveau numéro et corrigez-le dans la fiche de l'enfant.</p>
            @for (n of numeros; track n.tuteurId) {
              <div class="py-2 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
                <div><strong>{{ n.nom }}</strong>, {{ n.telephone }}<small class="d-block text-muted">Depuis le {{ n.depuis | date: 'dd/MM/yyyy' }}, {{ n.motif }}</small></div>
                <div class="d-flex flex-wrap gap-2">
                  @for (e of n.enfants; track e.id) { <a class="btn-pill btn-pill--contour" [routerLink]="['/ecole/eleves', e.id, 'fiche']">Fiche de {{ e.nom }}</a> }
                  <button type="button" class="btn-action btn-action--vert" (click)="numeroBon(n)">Le numéro est bon</button>
                </div>
              </div>
            }
          </div>
        }
        <div class="carte-arrondie">
          @if (annonceId) { <p class="mb-3">Messages d'une seule annonce. <a routerLink="/ecole/messages/historique">Voir tous les messages</a></p> }
          <form class="row g-2 mb-3" (ngSubmit)="charger(0)">
            <div class="col-md-4"><input class="form-control champ-arrondi" name="q" [(ngModel)]="q" placeholder="Parent, élève ou numéro" aria-label="Chercher un parent, un élève ou un numéro"></div>
            <div class="col-6 col-md-2"><select class="form-select champ-arrondi" name="type" [(ngModel)]="type" (ngModelChange)="charger(0)" aria-label="Type de message"><option value="">Tous les types</option>@for (t of lesTypes; track t) { <option [value]="t">{{ types[t] }}</option> }</select></div>
            <div class="col-6 col-md-2"><select class="form-select champ-arrondi" name="canal" [(ngModel)]="canal" (ngModelChange)="charger(0)" aria-label="Moyen d'envoi"><option value="">Tous les moyens</option>@for (c of lesCanaux; track c) { <option [value]="c">{{ canaux[c] }}</option> }</select></div>
            <div class="col-6 col-md-2"><select class="form-select champ-arrondi" name="statut" [(ngModel)]="statut" (ngModelChange)="charger(0)" aria-label="Résultat"><option value="">Tous les résultats</option>@for (s of lesStatuts; track s) { <option [value]="s">{{ statuts[s].libelle }}</option> }</select></div>
            <div class="col-6 col-md-2"><button type="submit" class="btn-pill btn-pill--plein w-100 justify-content-center">Chercher</button></div>
          </form>
          @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
          @if (page; as p) {
            @for (m of p.content; track m.id) {
              <div class="py-2 border-bottom">
                <div class="d-flex flex-wrap justify-content-between gap-2">
                  <span><strong>{{ m.destinataire }}</strong>@if (m.eleve) {, pour {{ m.eleve }}}</span>
                  <span><span class="badge-statut badge-statut--{{ statuts[m.statut].couleur }}">{{ statuts[m.statut].libelle }}</span></span>
                </div>
                <span class="d-block contenu">{{ m.contenu }}</span>
                <small class="text-muted d-block">{{ types[m.type] }}, {{ canaux[m.canal] }}{{ m.adresse ? ' au ' + m.adresse : '' }}, {{ m.creeLe | date: "dd/MM/yyyy 'à' HH:mm" }}@if (m.cout) {, {{ m.cout | number }} F CFA}@if (m.remplace) {, à la place d'un message non arrivé}</small>
                @if (m.erreur) { <small class="text-danger d-block">{{ m.erreur }}</small> }
              </div>
            } @empty { <p class="text-muted mb-0">Aucun message.</p> }
            @if (p.totalPages > 1) {
              <div class="d-flex justify-content-between align-items-center mt-3">
                <button type="button" class="btn-pill btn-pill--contour" [disabled]="p.first" (click)="charger(p.number - 1)">Précédent</button>
                <small class="text-muted">Page {{ p.number + 1 }} sur {{ p.totalPages }}</small>
                <button type="button" class="btn-pill btn-pill--contour" [disabled]="p.last" (click)="charger(p.number + 1)">Suivant</button>
              </div>
            }
          } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        </div>
      </div>
    </section>
  `,
  styles: ['.contenu { white-space: pre-line; overflow-wrap: anywhere; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class HistoriqueMessagesComponent implements OnInit {
  readonly types = TYPES_MESSAGE;
  readonly canaux = CANAUX_MESSAGE;
  readonly statuts = STATUTS_MESSAGE;
  readonly lesTypes: TypeMessageFamille[];
  readonly lesCanaux = Object.keys(CANAUX_MESSAGE) as CanalMessageFamille[];
  readonly lesStatuts = Object.keys(STATUTS_MESSAGE) as StatutMessageFamille[];
  numeros: NumeroAVerifierDto[] = [];
  page: Page<MessageFamilleDto> | null = null;
  q = '';
  type: TypeMessageFamille | '' = '';
  canal: CanalMessageFamille | '' = '';
  statut: StatutMessageFamille | '' = '';
  annonceId = '';
  erreur = '';

  constructor(private service: MessagesEcoleService, private route: ActivatedRoute, droits: DroitsEcoleService) {
    // Le serveur ne donne les montants qu'à ceux qui voient les paiements.
    this.lesTypes = (Object.keys(TYPES_MESSAGE) as TypeMessageFamille[]).filter((t) => droits.peut('PAIEMENTS_ENCAISSER') || !['PAIEMENT', 'ECHEANCE', 'REPONSE'].includes(t));
  }

  ngOnInit(): void {
    this.lesNumeros();
    this.route.queryParamMap.subscribe((p) => {
      this.annonceId = p.get('annonce') ?? '';
      this.charger(0);
    });
  }

  charger(page: number): void {
    this.erreur = '';
    this.service.lister({ q: this.q.trim(), type: this.type, canal: this.canal, statut: this.statut, annonceId: this.annonceId, page }).subscribe({ next: (p) => (this.page = p), error: (e: Error) => (this.erreur = e.message) });
  }

  private lesNumeros(): void {
    this.service.numeros().subscribe({ next: (n) => (this.numeros = n), error: () => undefined });
  }

  numeroBon(n: NumeroAVerifierDto): void {
    confirmer(`Le ${n.telephone} est bien le numéro de ${n.nom} ?`, 'Oui, il est bon', "L'école lui enverra de nouveau des SMS.").subscribe(() => executer(this.service.numeroBon(n.tuteurId), () => this.lesNumeros()));
  }
}
