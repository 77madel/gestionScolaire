import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import Swal from 'sweetalert2';
import { AccueilSignalementDto, FORMULAIRE, STATUTS_SIGNALEMENT, SignalementDto, StatutSignalement, VieScolaireService, executer } from '@core';

/** Signaler un harcèlement ou une violence à une seule personne de confiance, avec ou sans son nom. */
@Component({
  selector: 'app-signalements',
  imports: [DatePipe, FORMULAIRE],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Signalements</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (a; as a) {
          @if (a.destinataire) {
            <div class="carte-arrondie mb-3">
              <h6>Signalements reçus <span class="pastille-compte">{{ recus.length }}</span></h6>
              <p class="text-muted small">Vous seul pouvez les lire.</p>
              @for (s of recus; track s.id) {
                <form class="border-top py-3" (ngSubmit)="suivre(s)">
                  <div class="d-flex flex-wrap align-items-center gap-2"><strong class="me-auto">Reçu le {{ s.recuLe | date: 'dd/MM/yyyy' }}</strong><span class="badge-statut badge-statut--{{ statuts[s.statut].couleur }}">{{ statuts[s.statut].libelle }}</span></div>
                  <p class="texte my-2">{{ s.contenu }}</p>
                  <label class="form-label" [for]="'suivi' + $index">Mes notes</label><textarea [id]="'suivi' + $index" name="suivi" class="form-control champ-arrondi mb-2" rows="2" maxlength="4000" [(ngModel)]="s.suivi"></textarea>
                  <div class="d-flex flex-wrap gap-2"><select name="statut" class="form-select champ-arrondi w-auto" aria-label="Suivi" [(ngModel)]="s.statut">@for (t of listeStatuts; track t) { <option [value]="t">{{ statuts[t].libelle }}</option> }</select><button type="submit" class="btn-pill btn-pill--contour">Enregistrer</button></div>
                </form>
              } @empty { <p class="text-muted mb-0">Aucun signalement.</p> }
            </div>
          }
          @if (a.personne) {
            <form class="carte-arrondie" (ngSubmit)="envoyer()">
              <h6>Signaler un harcèlement ou une violence</h6>
              <p>Votre message va à <strong>{{ a.personne }}</strong>, et à personne d'autre. Il est chiffré. L'application ne garde pas votre nom, sauf si vous le demandez.</p>
              <p class="text-muted">En cas de danger immédiat, prévenez tout de suite un adulte{{ a.telephone ? ' ou appelez l’école au ' + a.telephone : '' }}.</p>
              <label class="form-label" for="contenu">Que se passe-t-il ? *</label>
              <textarea id="contenu" name="contenu" class="form-control champ-arrondi mb-3" rows="5" required minlength="10" maxlength="4000" placeholder="Qui, où, quand, depuis combien de temps" [(ngModel)]="contenu"></textarea>
              <div class="form-check mb-3"><input id="nom" name="nom" type="checkbox" class="form-check-input" [(ngModel)]="avecMonNom"><label class="form-check-label" for="nom">Écrire mon nom, pour qu'on puisse me répondre</label></div>
              <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Envoyer</button>
            </form>
          } @else { <div class="carte-arrondie"><p class="mb-0">L'école n'a pas encore choisi la personne qui reçoit les signalements. Parlez-en à un adulte de confiance{{ a.telephone ? ', ou appelez l’école au ' + a.telephone : '' }}.</p></div> }
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styles: ['.texte { white-space: pre-line; }'],
  styleUrls: ['../ecole/_ui-ecole.scss'],
})
export class SignalementsComponent implements OnInit {
  readonly statuts = STATUTS_SIGNALEMENT;
  readonly listeStatuts = Object.keys(STATUTS_SIGNALEMENT) as StatutSignalement[];
  a: AccueilSignalementDto | null = null;
  recus: SignalementDto[] = [];
  contenu = '';
  avecMonNom = false;
  occupe = false;
  erreur = '';

  constructor(private service: VieScolaireService) {}

  ngOnInit(): void {
    this.service.signalements().subscribe({
      next: (a) => {
        this.a = a;
        if (a.destinataire) this.lire();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  private lire(): void {
    this.service.signalementsRecus().subscribe({ next: (r) => (this.recus = r), error: (e: Error) => (this.erreur = e.message) });
  }

  envoyer(): void {
    this.occupe = true;
    executer(this.service.signaler(this.contenu, this.avecMonNom), () => {
      this.occupe = false;
      this.contenu = '';
      this.avecMonNom = false;
      if (this.a?.destinataire) this.lire();
      Swal.fire({ icon: 'success', title: 'Message envoyé', text: `${this.a?.personne} l'a reçu. Merci d'avoir parlé.` });
    }, () => (this.occupe = false));
  }

  suivre(s: SignalementDto): void {
    executer(this.service.suivreSignalement(s.id, s.statut, s.suivi), () => Swal.fire({ icon: 'success', title: 'Notes enregistrées', timer: 1500, showConfirmButton: false }));
  }
}
