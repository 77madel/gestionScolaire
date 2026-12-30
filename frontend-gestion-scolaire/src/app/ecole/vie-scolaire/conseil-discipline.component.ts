import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ConseilDisciplineDto, SiDroitEcoleDirective, VieScolaireService, executer, telecharger } from '@core';
import { OngletsVieScolaireComponent } from './onglets-vie-scolaire.component';

/** Les élèves à examiner ; l'application ne propose aucune sanction. */
@Component({
  selector: 'app-conseil-discipline',
  imports: [RouterLink, OngletsVieScolaireComponent, SiDroitEcoleDirective],
  template: `
    <section class="main-content">
      <app-onglets-vie-scolaire />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (liste) {
          <div class="carte-arrondie">
            <div class="d-flex flex-wrap align-items-center gap-2 mb-2">
              <p class="text-muted small mb-0 me-auto">Élèves à examiner sur la période en cours. La décision revient au conseil.</p>
              @if (liste.length) { <button type="button" class="btn-pill btn-pill--contour" (click)="excel()">Excel</button> }
            </div>
            @for (e of liste; track e.eleveId) {
              <div class="d-flex flex-wrap align-items-center gap-2 border-top py-3">
                <div class="me-auto"><strong>{{ e.eleve }}</strong>, {{ e.classe }}<small class="d-block text-muted">{{ e.incidents }} incident(s), {{ e.absences }} absence(s) non justifiée(s){{ e.sanctions.length ? '. Sanctions : ' + e.sanctions.join(', ').toLowerCase() : '' }}</small></div>
                @for (r of e.raisons; track r) { <span class="badge-statut badge-statut--orange">{{ r }}</span> }
                <a *siDroitEcole="'ELEVES_DOSSIER'" class="btn-pill btn-pill--contour" [routerLink]="['/ecole/eleves', e.eleveId, 'fiche']">Voir la fiche</a>
              </div>
            } @empty { <p class="text-muted mb-0 border-top pt-3">Aucun élève à examiner.</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ConseilDisciplineComponent implements OnInit {
  liste: ConseilDisciplineDto[] | null = null;
  erreur = '';

  constructor(private service: VieScolaireService) {}

  ngOnInit(): void {
    this.service.conseil().subscribe({ next: (l) => (this.liste = l), error: (e: Error) => (this.erreur = e.message) });
  }

  excel(): void {
    executer(this.service.conseilExcel(), (b) => telecharger(b, 'conseil-de-discipline.xlsx'));
  }
}
