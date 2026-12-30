import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { map } from 'rxjs';
import { AuthService, EXAMENS, EleveService, ExamenFamilleDto, ExamensEcoleService, RESULTATS_EXAMEN, Role, TuteurService } from '@core';
import { VoeuxFamilleComponent } from './voeux-famille.component';

/** Programme, place et résultats des examens d'un élève, et ses vœux d'orientation. */
@Component({
  selector: 'app-examens-famille',
  imports: [DatePipe, DecimalPipe, FormsModule, VoeuxFamilleComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Examens et orientation</h5></li></ul>
      <div class="section-body">
        @if (enfants.length > 1) {
          <select class="form-select champ-arrondi w-auto mb-3" [(ngModel)]="eleveId" (ngModelChange)="charger()" aria-label="Enfant">@for (e of enfants; track e.id) { <option [value]="e.id">{{ e.nom }}</option> }</select>
        }
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (eleveId) { <app-voeux-famille [eleveId]="eleveId" /> }
        @if (examens; as xs) {
          @for (x of xs; track $index) {
            <div class="carte-arrondie mb-3">
              <h6 class="mb-1">{{ x.libelle }}</h6>
              <small class="d-block text-muted mb-2">{{ libelles[x.type] }}@if (x.dateDebut) {, du {{ x.dateDebut | date: 'dd/MM/yyyy' }} au {{ x.dateFin | date: 'dd/MM/yyyy' }}}</small>
              @if (x.resultat; as r) { <p><span class="badge-statut badge-statut--{{ resultats[r].couleur }}">{{ resultats[r].libelle }}</span> {{ x.mention }}</p> }
              @if (x.moyenne !== null) { <p>Moyenne : <strong>{{ x.moyenne | number: '1.2-2' }} sur 20</strong>@if (x.rang) {, {{ x.rang }}{{ x.rang === 1 ? 'er' : 'e' }}}.</p> }
              @if (x.salle || x.centre || x.numeroPlace) { <p>{{ x.salle ?? (x.centre ? 'Centre : ' + x.centre : '') }}@if (x.place ?? x.numeroPlace) {, place <strong>{{ x.place ?? x.numeroPlace }}</strong>}</p> }
              @for (e of x.epreuves; track $index) {
                <div class="d-flex flex-wrap gap-2 border-top py-2"><span class="me-auto"><strong>{{ e.matiere }}</strong><small class="d-block text-muted">{{ e.jour | date: 'EEEE d MMMM' }}, {{ e.heureDebut.slice(0, 5) }} à {{ e.heureFin.slice(0, 5) }}</small></span>@if (e.note) { <strong>{{ e.note }}</strong> }</div>
              }
            </div>
          } @empty { <div class="carte-arrondie"><p class="text-muted mb-0">Aucun examen annoncé pour le moment.</p></div> }
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class ExamensFamilleComponent implements OnInit {
  readonly libelles = EXAMENS;
  readonly resultats = RESULTATS_EXAMEN;
  private readonly parent: boolean;
  enfants: { id: string; nom: string }[] = [];
  eleveId = '';
  examens: ExamenFamilleDto[] | null = null;
  erreur = '';

  constructor(private service: ExamensEcoleService, private tuteurs: TuteurService, private eleves: EleveService, auth: AuthService) {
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
    this.examens = null;
    this.erreur = '';
    this.service.pourLaFamille(demande).subscribe({
      next: (x) => { if (demande === this.eleveId) this.examens = x; },
      error: (e: Error) => { if (demande === this.eleveId) this.erreur = e.message; },
    });
  }
}
