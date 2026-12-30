import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { switchMap } from 'rxjs';
import {
  AnneeScolaireDto, AnneeScolaireService, DESTINATAIRES_ETAT, DestinataireEtat, EtatDemandeDto, EtatDemandeSaisieDto, FORMULAIRE, PilotageEcoleService, SiDroitEcoleDirective, aujourdhui, confirmer, demanderTexte, executer,
} from '@core';
import { EtatStatistiqueComponent } from './etat-statistique.component';
import { OngletsStatistiquesComponent } from './onglets-statistiques.component';

/** États demandés par le CAP et l'académie : noter la demande, relire les chiffres, puis noter l'envoi. */
@Component({
  selector: 'app-etats',
  imports: [DatePipe, FORMULAIRE, SiDroitEcoleDirective, OngletsStatistiquesComponent, EtatStatistiqueComponent],
  template: `
    <section class="main-content">
      <app-onglets-statistiques />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie mb-3">
          <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0 me-auto">Demandes de l'administration</h6><button *siDroitEcole="'DIRECTION'" type="button" class="btn-pill btn-pill--plein" [hidden]="saisie" (click)="noter()">Noter une demande</button></div>
          @if (saisie; as s) {
            <form class="d-flex flex-wrap align-items-end gap-2 border-top mt-3 pt-3" (ngSubmit)="enregistrer(s)">
              <div><label class="form-label" for="destinataire">Demandé par *</label><select id="destinataire" name="destinataire" class="form-select champ-arrondi" required [(ngModel)]="s.destinataire">@for (d of listeDestinataires; track d) { <option [value]="d">{{ destinataires[d] }}</option> }</select></div>
              <div><label class="form-label" for="anneeDemande">Année *</label><select id="anneeDemande" name="annee" class="form-select champ-arrondi" required [(ngModel)]="s.anneeId">@for (a of annees; track a.id) { <option [value]="a.id">{{ a.libelle }}</option> }</select></div>
              <div><label class="form-label" for="situation">Chiffres au *</label><input id="situation" name="situation" type="date" class="form-control champ-arrondi" required [(ngModel)]="s.dateSituation"></div>
              <div><label class="form-label" for="rendre">À rendre le</label><input id="rendre" name="rendre" type="date" class="form-control champ-arrondi" [min]="s.dateSituation" [(ngModel)]="s.aRendreLe"></div>
              <div class="flex-grow-1"><label class="form-label" for="objet">Objet</label><input id="objet" name="objet" class="form-control champ-arrondi" maxlength="150" placeholder="Ex. Rapport de rentrée" [(ngModel)]="s.objet"></div>
              <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
              <button type="button" class="btn-pill btn-pill--contour" (click)="saisie = null">Annuler</button>
            </form>
          }
          @for (d of demandes; track d.id) {
            <div class="d-flex flex-wrap align-items-center gap-2 border-top mt-3 pt-3">
              <div class="me-auto"><strong>{{ destinataires[d.destinataire] }}{{ d.objet ? ', ' + d.objet : '' }}</strong>
                <small class="d-block text-muted">Chiffres au {{ d.dateSituation | date: 'dd/MM/yyyy' }}, année {{ d.annee }}@if (d.transmisLe) {. Envoyé le {{ d.transmisLe | date: 'dd/MM/yyyy' }}{{ d.transmisPar ? ' par ' + d.transmisPar : '' }}{{ d.remarque ? ' : ' + d.remarque : '' }}} @else if (d.aRendreLe) {, à rendre le {{ d.aRendreLe | date: 'dd/MM/yyyy' }}}</small></div>
              @if (d.transmisLe) { <span class="badge-statut badge-statut--vert">Envoyé</span> } @else if (d.aRendreLe && d.aRendreLe < jour) { <span class="badge-statut badge-statut--rouge">En retard</span> } @else { <span class="badge-statut badge-statut--orange">À envoyer</span> }
              @if (d.dateSituation <= jour) { <button type="button" class="btn-pill btn-pill--contour" (click)="voir(d.id, !!d.transmisLe)">Voir les chiffres</button> }
              @if (!d.transmisLe) {
                <ng-container *siDroitEcole="'DIRECTION'">
                  @if (d.dateSituation <= jour) { <button type="button" class="btn-pill btn-pill--plein" (click)="envoyer(d)">Noter l'envoi</button> }
                  <button type="button" class="btn-icone btn-icone--rouge" title="Retirer" aria-label="Retirer la demande" (click)="retirer(d)"><i class="fas fa-trash"></i></button>
                </ng-container>
              }
            </div>
          } @empty { @if (demandes && !saisie) { <p class="text-muted mt-3 mb-0">Aucune demande notée. Vous serez prévenu une semaine avant la date, puis la veille.</p> } }
        </div>
        <div class="carte-arrondie">
          <div class="d-flex flex-wrap align-items-end gap-2 mb-3">
            <div><label class="form-label" for="annee">Année</label><select id="annee" class="form-select champ-arrondi" [(ngModel)]="anneeId">@for (a of annees; track a.id) { <option [value]="a.id">{{ a.libelle }}</option> }</select></div>
            <div><label class="form-label" for="au">Chiffres au</label><input id="au" type="date" class="form-control champ-arrondi" [max]="jour" [(ngModel)]="au"></div>
            <button type="button" class="btn-pill btn-pill--contour" [disabled]="!anneeId || !au" (click)="voir({ anneeId, au }, false)">Voir les chiffres</button>
          </div>
          @if (vu; as v) { <app-etat-statistique id="etat" [quoi]="v.quoi" [envoye]="v.envoye" /> } @else { <p class="text-muted mb-0">Effectifs par niveau, sexe, âge et statut, redoublants, abandons et personnel : tout se remplit seul à la date choisie.</p> }
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class EtatsComponent implements OnInit {
  readonly destinataires = DESTINATAIRES_ETAT;
  readonly listeDestinataires = Object.keys(DESTINATAIRES_ETAT) as DestinataireEtat[];
  readonly jour = aujourdhui();
  annees: AnneeScolaireDto[] = [];
  anneeId = '';
  au = this.jour;
  demandes: EtatDemandeDto[] | null = null;
  saisie: EtatDemandeSaisieDto | null = null;
  vu: { quoi: string | { anneeId: string; au: string }; envoye: boolean } | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: PilotageEcoleService, private listeAnnees: AnneeScolaireService) {}

  ngOnInit(): void {
    this.listeAnnees.findAll().subscribe({
      next: (annees) => {
        this.annees = [...annees].sort((a, b) => b.dateDebut.localeCompare(a.dateDebut));
        this.anneeId = (annees.find((a) => a.statut === 'ACTIVE') ?? this.annees[0])?.id ?? '';
      },
      error: (e: Error) => (this.erreur = e.message),
    });
    this.charger();
  }

  charger(): void {
    this.service.etats().subscribe({ next: (l) => (this.demandes = l), error: (e: Error) => (this.erreur = e.message) });
  }

  noter(): void {
    this.saisie = { destinataire: 'CAP', objet: null, anneeId: this.anneeId, dateSituation: this.jour, aRendreLe: null };
  }

  enregistrer(s: EtatDemandeSaisieDto): void {
    this.occupe = true;
    executer(this.service.demander({ ...s, aRendreLe: s.aRendreLe || null }), () => {
      this.occupe = false;
      this.saisie = null;
      this.charger();
    }, () => (this.occupe = false));
  }

  voir(quoi: string | { anneeId: string; au: string }, envoye: boolean): void {
    this.vu = { quoi, envoye };
    setTimeout(() => document.getElementById('etat')?.scrollIntoView({ behavior: 'smooth', block: 'start' }));
  }

  envoyer(d: EtatDemandeDto): void {
    const suite = demanderTexte("Comment l'avez-vous envoyé ? Les chiffres ne changeront plus.", "Noter l'envoi", 500, 'Ex. Déposé au CAP, reçu signé').pipe(switchMap((r) => this.service.transmettre(d.id, r)));
    executer(suite, () => {
      this.vu = null;
      this.charger();
    });
  }

  retirer(d: EtatDemandeDto): void {
    executer(confirmer('Retirer cette demande ?', 'Retirer').pipe(switchMap(() => this.service.retirer(d.id))), () => this.charger());
  }
}
