import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { FORMULAIRE, MessagesEcoleService, RendezVousDto, STATUTS_RENDEZ_VOUS, TYPES_RENDEZ_VOUS, TuteurDto, TuteurService, aujourdhui, confirmer, demanderTexte, executer } from '@core';
import Swal from 'sweetalert2';

/** Le parent répond aux invitations de l'école, ou demande un rendez-vous. */
@Component({
  selector: 'app-rendez-vous-famille',
  imports: [FORMULAIRE, DatePipe],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Rendez-vous avec l'école</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (liste; as l) {
          <div class="carte-arrondie mb-3">
            @for (r of l; track r.id) {
              <div class="py-3 border-bottom">
                <strong>{{ r.dateHeure | date: "EEEE d MMMM 'à' HH:mm" }}</strong> <span class="badge-statut badge-statut--{{ statut(r).couleur }}">{{ statut(r).libelle }}</span>
                <span class="d-block">{{ types[r.type] }}, au sujet de {{ r.eleve }} : {{ r.objet }}</span>
                @if (r.reponse) { <small class="d-block text-muted">« {{ r.reponse }} »</small> }
                @if (ouvert(r)) {
                  <div class="d-flex flex-wrap gap-2 mt-2">
                    @if (r.demandeParParent) { <button type="button" class="btn-pill btn-pill--contour" (click)="annuler(r)">Annuler</button> }
                    @else {
                      @if (r.statut !== 'CONFIRME') { <button type="button" class="btn-pill btn-pill--plein" (click)="venir(r)">Je viendrai</button> }
                      @if (r.statut !== 'REPORTE') { <button type="button" class="btn-pill btn-pill--contour" (click)="refuser(r)">Je ne peux pas</button> }
                    }
                  </div>
                }
              </div>
            } @empty { <p class="text-muted mb-0">Aucun rendez-vous.</p> }
          </div>
          @if (enfants.length) {
            @if (formulaire) {
              <form class="carte-arrondie" (ngSubmit)="demander()">
                <h6>Demander un rendez-vous</h6>
                @if (enfants.length > 1) {
                  <label class="form-label" for="enfant">Au sujet de</label>
                  <select id="enfant" class="form-select champ-arrondi mb-3" name="enfant" [(ngModel)]="eleveId">@for (e of enfants; track e.eleveId) { <option [value]="e.eleveId">{{ e.eleveNomComplet }}</option> }</select>
                }
                <label class="form-label" for="quand">Date et heure souhaitées</label>
                <input id="quand" type="datetime-local" required class="form-control champ-arrondi mb-3" name="quand" [min]="minimum" [(ngModel)]="quand">
                <label class="form-label" for="objet">Sujet</label>
                <input id="objet" required maxlength="200" class="form-control champ-arrondi mb-3" name="objet" [(ngModel)]="objet" placeholder="Parler des résultats">
                <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Envoyer la demande</button>
                <button type="button" class="btn-pill btn-pill--contour ms-2" (click)="formulaire = false">Fermer</button>
              </form>
            } @else { <button type="button" class="btn-pill btn-pill--plein" (click)="formulaire = true">Demander un rendez-vous</button> }
          }
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class RendezVousFamilleComponent implements OnInit {
  readonly types = TYPES_RENDEZ_VOUS;
  readonly minimum = `${aujourdhui()}T00:00`;
  liste: RendezVousDto[] | null = null;
  enfants: TuteurDto[] = [];
  eleveId = '';
  quand = '';
  objet = '';
  formulaire = false;
  occupe = false;
  erreur = '';

  constructor(private service: MessagesEcoleService, private tuteurs: TuteurService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.charger();
    this.tuteurs.moi().subscribe({
      next: (e) => {
        this.enfants = e;
        // Venu d'un bulletin : la demande est déjà commencée.
        const venu = this.route.snapshot.queryParamMap;
        this.eleveId = e.find((x) => x.eleveId === venu.get('eleve'))?.eleveId ?? e[0]?.eleveId ?? '';
        this.objet = venu.get('objet')?.slice(0, 200) ?? '';
        this.formulaire = !!this.objet;
      },
      error: () => undefined,
    });
  }

  private charger(): void {
    this.service.mesRendezVous().subscribe({ next: (l) => (this.liste = l), error: (e: Error) => (this.erreur = e.message) });
  }

  ouvert(r: RendezVousDto): boolean {
    return new Date(r.dateHeure) > new Date() && (r.statut === 'PROPOSE' || r.statut === 'CONFIRME' || r.statut === 'REPORTE');
  }

  statut(r: RendezVousDto): { libelle: string; couleur: string } {
    if (r.statut === 'PROPOSE') return r.demandeParParent ? { libelle: "L'école doit répondre", couleur: 'gris' } : { libelle: 'À confirmer', couleur: 'orange' };
    return r.statut === 'REPORTE' ? { libelle: "L'école va proposer une autre date", couleur: 'gris' } : STATUTS_RENDEZ_VOUS[r.statut];
  }

  venir(r: RendezVousDto): void {
    executer(this.service.repondre(r.id, true), () => this.charger());
  }

  refuser(r: RendezVousDto): void {
    demanderTexte('Vous ne pouvez pas venir ?', "Prévenir l'école", 200, 'Dites quand vous êtes libre').subscribe((texte) => executer(this.service.repondre(r.id, false, texte), () => this.charger()));
  }

  annuler(r: RendezVousDto): void {
    confirmer('Annuler votre demande ?', 'Annuler la demande').subscribe(() => executer(this.service.repondre(r.id, false), () => this.charger()));
  }

  demander(): void {
    this.occupe = true;
    executer(this.service.demander(this.eleveId, this.quand, this.objet.trim()), () => {
      this.occupe = this.formulaire = false;
      this.quand = this.objet = '';
      this.charger();
      Swal.fire({ icon: 'success', title: 'Demande envoyée', text: "L'école vous répondra ici.", timer: 2200, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}
