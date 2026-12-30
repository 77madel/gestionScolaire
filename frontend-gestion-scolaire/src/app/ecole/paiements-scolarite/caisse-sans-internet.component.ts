import { DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { CaisseHorsLigneService, EleveAEncaisser, FORMULAIRE, FRAIS, PreparationCaisseDto, RecuGarde, TypeFrais, cles } from '@core';
import { imprimerRecu } from './recu-provisoire';
import { RecusSansInternetComponent } from './recus-sans-internet.component';

/** Recevoir des espèces quand la connexion est coupée. Les autres moyens de paiement attendent son retour. */
@Component({
  selector: 'app-caisse-sans-internet',
  imports: [DecimalPipe, FORMULAIRE, FeatherModule, RecusSansInternetComponent],
  styleUrls: ['../_ui-ecole.scss'],
  template: `
    @if (!p) { <div class="alert alert-warning">Pas de connexion, et la caisse n'a pas encore été ouverte sur cet appareil. Il faut l'ouvrir une fois avec internet pour qu'elle marche ensuite sans.</div> }
    @else if (!p.ouverte) { <div class="alert alert-warning">Pas de connexion. Votre école a fermé la caisse sans internet : attendez que la connexion revienne.</div> }
    @else {
      <div class="alert alert-info">Pas de connexion : vous pouvez recevoir des espèces. Les reçus de cet appareil commencent par {{ p.serie }}.</div>
      @if (dernier; as d) {
        <div class="alert alert-success d-flex flex-wrap align-items-center gap-2"><span class="me-auto"><strong>{{ d.envoi.montant | number }} FCFA reçus.</strong> Reçu {{ d.numeroRecu }}, {{ d.envoi.eleveNom }}.</span>
          <button type="button" class="btn-pill btn-pill--plein" (click)="imprimer(d)"><i-feather name="printer" class="icon-16"></i-feather> Imprimer le reçu</button></div>
      }
      <div class="carte-arrondie mb-3">
        @if (!eleve) {
          <label class="form-label" for="qui">Élève</label>
          <input id="qui" type="search" class="form-control champ-arrondi" [(ngModel)]="recherche" (ngModelChange)="trouves = caisse.chercher(recherche)" placeholder="Nom, prénom ou matricule" autocomplete="off">
          @if (recherche.trim()) {
            <div class="resultats-eleves mt-3">
              @for (e of trouves; track e.id) {
                <button type="button" class="resultat-eleve" (click)="choisir(e)"><span class="resultat-eleve__avatar">{{ e.prenom[0] }}{{ e.nom[0] }}</span>
                  <span>{{ e.prenom }} {{ e.nom }}@if (e.matricule) {, {{ e.matricule }}} ({{ e.classe }})</span></button>
              } @empty { <p class="text-muted p-3 mb-0">Aucun élève trouvé sur cet appareil.</p> }
            </div>
          }
        } @else {
          <div class="eleve-bandeau mb-3"><span class="eleve-bandeau__avatar">{{ eleve.prenom[0] }}{{ eleve.nom[0] }}</span>
            <span class="eleve-bandeau__nom">{{ eleve.prenom }} {{ eleve.nom }}@if (eleve.matricule) {, {{ eleve.matricule }}} <small class="text-muted d-block">{{ eleve.classe }}</small></span>
            <button type="button" class="btn-pill btn-pill--contour" (click)="eleve = null">Autre élève</button></div>
          @if (eleve.enAttente) { <p class="text-muted">Son inscription n'est pas encore validée.</p> }
          @if (!eleve.sansTarif && !eleve.reste) { <div class="alert alert-success mb-0">Cet élève ne doit plus rien pour cette année.</div> }
          @else {
            <form (ngSubmit)="encaisser(eleve)">
              @if (eleve.sansTarif) {
                <div class="mb-3"><label class="form-label" for="type">Pour *</label><select id="type" name="type" class="form-select champ-arrondi" [(ngModel)]="type" [required]="!eleve.inscription">
                  @if (eleve.inscription) { <option value="">Ce qui est dû en premier</option> }
                  @for (f of listeFrais; track f) { <option [value]="f">{{ frais[f] }}</option> }</select></div>
              }
              <div class="mb-3"><label class="form-label" for="montant">Espèces reçues (FCFA) *</label>
                <input id="montant" name="montant" type="number" inputmode="numeric" step="1" min="1" [max]="eleve.sansTarif ? null : eleve.reste" class="form-control champ-arrondi fs-5" [(ngModel)]="montant" required>
                @if (!eleve.sansTarif) { <small class="text-muted">Reste à payer d'après le dernier compte connu : {{ eleve.reste | number }} FCFA.</small> }</div>
              <button type="submit" class="btn-pill btn-pill--plein">Enregistrer et imprimer le reçu</button>
            </form>
          }
        }
      </div>
    }
    <app-recus-sans-internet></app-recus-sans-internet>`,
})
export class CaisseSansInternetComponent implements OnInit {
  readonly frais = FRAIS;
  readonly listeFrais = cles(FRAIS);
  p: PreparationCaisseDto | null = null;
  recherche = '';
  trouves: EleveAEncaisser[] = [];
  eleve: EleveAEncaisser | null = null;
  montant: number | null = null;
  type: TypeFrais | '' = '';
  dernier: RecuGarde | null = null;

  constructor(readonly caisse: CaisseHorsLigneService) {}

  ngOnInit(): void {
    this.p = this.caisse.preparation;
  }

  choisir(e: EleveAEncaisser): void {
    this.eleve = e;
    this.montant = null;
    this.type = e.inscription || !e.sansTarif ? '' : 'TRANCHE_SCOLARITE';
    this.dernier = null;
  }

  encaisser(e: EleveAEncaisser): void {
    this.dernier = this.caisse.encaisser(e, this.montant as number, this.type || null);
    this.eleve = null;
    this.recherche = '';
    this.trouves = [];
    this.imprimer(this.dernier);
  }

  imprimer(r: RecuGarde): void {
    imprimerRecu(r, this.p as PreparationCaisseDto);
  }
}
