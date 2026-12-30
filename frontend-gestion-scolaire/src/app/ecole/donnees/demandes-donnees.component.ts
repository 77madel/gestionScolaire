import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DemandeDonneesDto, DemandesDonneesDto, DonneesEcoleService, FORMULAIRE, STATUTS_DEMANDE_DONNEES, TYPES_DEMANDE_DONNEES, TypeDemandeDonnees, executer } from '@core';
import { ChoixEleveComponent, EleveChoisi } from '../partage/choix-eleve.component';
import { OngletsDonneesComponent } from './onglets-donnees.component';

/** Ce que les familles demandent sur les données de leur enfant, et la réponse de la direction. */
@Component({
  selector: 'app-demandes-donnees',
  imports: [DatePipe, RouterLink, FORMULAIRE, OngletsDonneesComponent, ChoixEleveComponent],
  template: `
    <section class="main-content">
      <app-onglets-donnees />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie mb-3">
          <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0 me-auto">À répondre</h6><button type="button" class="btn-pill btn-pill--contour" [hidden]="papier" (click)="papier = { demandeur: '', type: 'ACCES', message: '' }">Noter une demande sur papier</button></div>
          @if (papier; as p) {
            <form class="border-top mt-3 pt-3" (ngSubmit)="enregistrer(p)">
              <div class="row">
                <div class="col-md-4 mb-3"><app-choix-eleve (eleve)="eleve = $event" /></div>
                <div class="col-md-4 mb-3"><label class="form-label" for="demandeur">Demandé par *</label><input id="demandeur" name="demandeur" class="form-control champ-arrondi" maxlength="150" required placeholder="Ex. Fanta Traoré, sa mère" [(ngModel)]="p.demandeur"></div>
                <div class="col-md-4 mb-3"><label class="form-label" for="type">Demande *</label><select id="type" name="type" class="form-select champ-arrondi" required [(ngModel)]="p.type">@for (t of listeTypes; track t) { <option [value]="t">{{ types[t].libelle }}</option> }</select></div>
                @if (types[p.type].precision; as exemple) { <div class="col-12 mb-3"><label class="form-label" for="message">Précision *</label><textarea id="message" name="message" class="form-control champ-arrondi" rows="2" maxlength="1000" required [placeholder]="exemple" [(ngModel)]="p.message"></textarea></div> }
              </div>
              <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="!eleve || occupe">Enregistrer</button>
              <button type="button" class="btn-pill btn-pill--contour" (click)="papier = null">Annuler</button>
            </form>
          }
          @for (d of demandes?.attente; track d.id) {
            <div class="border-top mt-3 pt-3">
              <div class="d-flex flex-wrap align-items-center gap-2">
                <div class="me-auto"><strong>{{ types[d.type].libelle }}</strong> : <a [routerLink]="['/ecole/eleves', d.eleveId, 'fiche']">{{ d.eleve }}</a>
                  <small class="d-block text-muted">Demandé par {{ d.demandeur }}{{ d.papier ? ', sur papier' : '' }}, le {{ d.recueLe | date: 'dd/MM/yyyy' }}</small></div>
                <button type="button" class="btn-pill btn-pill--plein" [hidden]="reponse?.id === d.id" (click)="repondre(d)">Répondre</button>
              </div>
              @if (d.message) { <p class="mb-0 mt-2 texte">« {{ d.message }} »</p> }
              @if (reponse?.id === d.id && reponse; as r) {
                <form class="mt-3" (ngSubmit)="envoyer(r)">
                  <div class="onglet-segmente mb-2"><button type="button" class="onglet-segmente__bouton" [class.onglet-segmente__bouton--actif]="r.accepte" (click)="r.accepte = true">Accepter</button><button type="button" class="onglet-segmente__bouton" [class.onglet-segmente__bouton--actif]="!r.accepte" (click)="r.accepte = false">Refuser</button></div>
                  @if (r.accepte) { <p class="text-muted small mb-2">{{ aFaire(d) }}</p> }
                  <label class="form-label" for="reponse">{{ r.accepte ? 'Votre réponse à la famille' : 'Pourquoi refusez-vous ?' }} *</label>
                  <textarea id="reponse" name="reponse" class="form-control champ-arrondi mb-2" rows="2" maxlength="1000" required [(ngModel)]="r.texte"></textarea>
                  <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe">{{ d.papier ? 'Enregistrer la réponse' : 'Envoyer la réponse' }}</button>
                  <button type="button" class="btn-pill btn-pill--contour" (click)="reponse = null">Annuler</button>
                </form>
              }
            </div>
          } @empty { @if (demandes && !papier) { <p class="text-muted mt-3 mb-0">Aucune demande en attente. Une famille fait sa demande depuis son espace ; vous êtes prévenu.</p> } }
        </div>
        @if (demandes?.traitees?.length) {
          <div class="carte-arrondie">
            <h6>Déjà répondu</h6>
            @for (d of demandes!.traitees; track d.id) {
              <div class="d-flex flex-wrap align-items-center gap-2 border-top py-2">
                <div class="me-auto"><strong>{{ types[d.type].libelle }}</strong> : {{ d.eleve }}, par {{ d.demandeur }}<small class="d-block text-muted texte">Le {{ d.traiteeLe | date: 'dd/MM/yyyy' }}{{ d.traiteePar ? ', ' + d.traiteePar : '' }} : {{ d.reponse }}</small></div>
                <span class="badge-statut badge-statut--{{ statuts[d.statut].couleur }}">{{ statuts[d.statut].libelle }}</span>
              </div>
            }
          </div>
        }
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; overflow-wrap: anywhere; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class DemandesDonneesComponent implements OnInit {
  readonly types = TYPES_DEMANDE_DONNEES;
  readonly listeTypes = Object.keys(TYPES_DEMANDE_DONNEES) as TypeDemandeDonnees[];
  readonly statuts = STATUTS_DEMANDE_DONNEES;
  demandes: DemandesDonneesDto | null = null;
  papier: { demandeur: string; type: TypeDemandeDonnees; message: string } | null = null;
  eleve: EleveChoisi | null = null;
  reponse: { id: string; accepte: boolean; texte: string } | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: DonneesEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    this.service.demandes().subscribe({ next: (d) => (this.demandes = d), error: (e: Error) => (this.erreur = e.message) });
  }

  aFaire(d: DemandeDonneesDto): string {
    if (d.type !== 'ACCES') return "Faites d'abord le changement dans la fiche de l'élève, puis répondez ici : cette page ne change rien toute seule.";
    return d.papier ? "Téléchargez le dossier de l'élève depuis Documents, puis remettez-le à la famille." : 'La famille pourra télécharger pendant 30 jours : fiche, parcours, bulletins publiés, documents et pièces.';
  }

  repondre(d: DemandeDonneesDto): void {
    this.reponse = { id: d.id, accepte: true, texte: d.type === 'ACCES' && !d.papier ? 'Le dossier est prêt : vous pouvez le télécharger.' : '' };
  }

  enregistrer(p: { demandeur: string; type: TypeDemandeDonnees; message: string }): void {
    if (this.eleve) this.agir(this.service.papier({ eleveId: this.eleve.id, demandeur: p.demandeur, type: p.type, message: this.types[p.type].precision ? p.message : null }));
  }

  envoyer(r: { id: string; accepte: boolean; texte: string }): void {
    this.agir(this.service.repondre(r.id, r.accepte, r.texte));
  }

  private agir(action: ReturnType<DonneesEcoleService['papier']>): void {
    this.occupe = true;
    executer(action, () => {
      this.occupe = false;
      this.papier = this.reponse = this.eleve = null;
      this.charger();
    }, () => (this.occupe = false));
  }
}
