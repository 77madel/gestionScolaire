import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { AnneeScolaireDto, AnneeScolaireService, ClasseDecisionsDto, PassageEcoleService } from '@core';
import { OngletsPassageComponent } from './onglets-passage.component';

/** Où en est le conseil de fin d'année, classe par classe. */
@Component({
  selector: 'app-decisions',
  imports: [RouterLink, OngletsPassageComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Passage et orientation</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        @if (annee) { <li class="breadcrumb-item">Année {{ annee.libelle }}</li> }
      </ul>
      <div class="section-body">
        <app-onglets-passage />
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (classes; as cs) {
          <div class="carte-arrondie">
            <p class="text-muted">À la fin du dernier trimestre, DoniSo propose une décision pour chaque élève pendant la nuit. Rien ne change tant que le conseil n'a pas validé.</p>
            <div class="table-responsive">
              <table class="table table-generique align-middle mb-0">
                <thead><tr><th>Classe</th><th>Élèves</th><th>Décisions</th><th class="text-end">Actions</th></tr></thead>
                <tbody>
                  @for (c of cs; track c.classeId) {
                    <tr>
                      <td><strong>{{ c.classe }}</strong></td><td>{{ c.eleves }}</td>
                      <td><div class="d-flex flex-wrap gap-1">
                        @if (c.enAttente) { <span class="badge-statut badge-statut--orange">{{ c.enAttente }} à valider</span> }
                        @if (c.validees) { <span class="badge-statut badge-statut--vert">{{ c.validees }} validée{{ c.validees > 1 ? 's' : '' }}</span> }
                        @if (c.sansProposition) { <span class="badge-statut badge-statut--gris">{{ c.sansProposition }} sans proposition</span> }
                      </div></td>
                      <td class="text-end"><a class="btn-pill btn-pill--contour" [routerLink]="['/ecole/decisions-fin-annee/classe', c.classeId]">Ouvrir</a></td>
                    </tr>
                  } @empty { <tr><td colspan="4" class="text-center text-muted py-4">Aucune classe avec des élèves cette année.</td></tr> }
                </tbody>
              </table>
            </div>
          </div>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class DecisionsComponent implements OnInit {
  annee: AnneeScolaireDto | null = null;
  classes: ClasseDecisionsDto[] | null = null;
  erreur = '';

  constructor(private service: PassageEcoleService, private annees: AnneeScolaireService) {}

  ngOnInit(): void {
    this.annees.findActive().pipe(switchMap((a) => {
      this.annee = a;
      return this.service.classes(a.id);
    })).subscribe({ next: (c) => (this.classes = c), error: (e: Error) => (this.erreur = e.message) });
  }
}
