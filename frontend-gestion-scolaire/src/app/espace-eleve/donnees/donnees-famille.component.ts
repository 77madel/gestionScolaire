import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { map } from 'rxjs';
import {
  AuthService, DemandeDonneesDto, DonneesEcoleService, EleveService, FORMULAIRE, ProfilService, Role, STATUTS_DEMANDE_DONNEES, TYPES_DEMANDE_DONNEES, TuteurService, TypeDemandeDonnees, executer, telecharger,
} from '@core';

/** La famille demande à voir, corriger, refuser ou effacer des données, et suit la réponse. */
@Component({
  selector: 'app-donnees-famille',
  imports: [DatePipe, RouterLink, FORMULAIRE],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Données personnelles</h5></li></ul>
      <div class="section-body">
        @if (enfants.length > 1) {
          <select class="form-select champ-arrondi w-auto mb-3" [(ngModel)]="eleveId" (ngModelChange)="charger()" aria-label="Enfant">@for (e of enfants; track e.id) { <option [value]="e.id">{{ e.nom }}</option> }</select>
        }
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (eleveId) {
          <form class="carte-arrondie mb-3" (ngSubmit)="envoyer()">
            <h6>Faire une demande à l'école</h6>
            <p class="text-muted">Vous avez le droit de voir ces données, de les corriger, de refuser une utilisation ou d'en faire effacer.@if (profil.profil()?.etablissementId; as id) { <a [routerLink]="['/donnees-ecole', id]" target="_blank"> Ce que l'école garde</a>}</p>
            <div class="mb-3">@for (t of listeTypes; track t) { <div class="form-check mb-1"><input type="radio" name="type" class="form-check-input" [id]="t" [value]="t" [(ngModel)]="type"><label class="form-check-label" [for]="t">{{ types[t].libelle }}</label></div> }</div>
            @if (types[type].precision; as exemple) { <div class="mb-3"><label class="form-label" for="message">Précisez *</label><textarea id="message" name="message" class="form-control champ-arrondi" rows="3" maxlength="1000" required [placeholder]="exemple" [(ngModel)]="message"></textarea></div> }
            <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Envoyer la demande</button>
          </form>
          <div class="carte-arrondie">
            <h6>Mes demandes</h6>
            @for (d of demandes; track d.id) {
              <div class="border-top py-2">
                <div class="d-flex flex-wrap align-items-center gap-2"><span class="me-auto"><strong>{{ types[d.type].libelle }}</strong><small class="d-block text-muted">Le {{ d.recueLe | date: 'dd/MM/yyyy' }}{{ d.message ? ' : ' + d.message : '' }}</small></span><span class="badge-statut badge-statut--{{ statuts[d.statut].couleur }}">{{ statuts[d.statut].libelle }}</span></div>
                @if (d.reponse) { <p class="mb-1 mt-1 texte"><strong>L'école :</strong> {{ d.reponse }}</p> }
                @if (d.dossier) { <button type="button" class="btn-pill btn-pill--plein mt-1" [disabled]="occupe" (click)="prendre(d)">Télécharger le dossier</button> }
              </div>
            } @empty { @if (demandes) { <p class="text-muted mb-0">Aucune demande pour le moment.</p> } }
          </div>
        }
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; overflow-wrap: anywhere; }'],
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class DonneesFamilleComponent implements OnInit {
  readonly types = TYPES_DEMANDE_DONNEES;
  readonly listeTypes = Object.keys(TYPES_DEMANDE_DONNEES) as TypeDemandeDonnees[];
  readonly statuts = STATUTS_DEMANDE_DONNEES;
  private readonly parent: boolean;
  enfants: { id: string; nom: string }[] = [];
  eleveId = '';
  type: TypeDemandeDonnees = 'ACCES';
  message = '';
  demandes: DemandeDonneesDto[] | null = null;
  occupe = false;
  erreur = '';

  constructor(private service: DonneesEcoleService, private tuteurs: TuteurService, private eleves: EleveService, readonly profil: ProfilService, auth: AuthService) {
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
    const demande = this.eleveId;
    this.demandes = null;
    this.service.lesMiennes(demande).subscribe({ next: (d) => { if (demande === this.eleveId) this.demandes = d; }, error: (e: Error) => (this.erreur = e.message) });
  }

  envoyer(): void {
    this.occupe = true;
    executer(this.service.demander(this.eleveId, this.type, this.types[this.type].precision ? this.message : null), () => {
      this.occupe = false;
      this.message = '';
      this.charger();
    }, () => (this.occupe = false));
  }

  prendre(d: DemandeDonneesDto): void {
    this.occupe = true;
    executer(this.service.dossier(this.eleveId, d.id), (z) => {
      this.occupe = false;
      telecharger(z, 'dossier.zip');
    }, () => (this.occupe = false));
  }
}
