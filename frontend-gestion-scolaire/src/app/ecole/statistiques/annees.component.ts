import { Component, OnInit } from '@angular/core';
import { AnneeResultatsDto, PilotageEcoleService, executer, telecharger } from '@core';
import { OngletsStatistiquesComponent } from './onglets-statistiques.component';

/** Les années côte à côte, et la réussite à l'école face à celle du DEF et du baccalauréat. */
@Component({
  selector: 'app-annees-comparees',
  imports: [OngletsStatistiquesComponent],
  template: `
    <section class="main-content">
      <app-onglets-statistiques />
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (annees) {
          <div class="carte-arrondie mb-3">
            <div class="d-flex align-items-center mb-2"><h6 class="mb-0">Résultats de l'école</h6><button type="button" class="btn-pill btn-pill--contour ms-auto" (click)="excel()">Excel</button></div>
            <div class="table-responsive"><table class="table table-generique align-middle mb-2">
              <thead><tr><th>Année</th><th>Élèves</th><th>Filles</th><th>Ont la moyenne</th><th>Passages</th><th>Redoublements</th><th>Taux de passage</th><th>Abandons</th></tr></thead>
              <tbody>@for (a of annees; track a.anneeId) {
                <tr>
                  <td><strong>{{ a.annee }}</strong>@if (a.enCours) { <span class="badge-statut badge-statut--bleu ms-2">En cours</span> }</td><td>{{ a.eleves }}</td><td>{{ a.filles }}</td>
                  <td>@if (a.reussite !== null) { {{ a.reussite }} %<span class="jauge"><span [style.width.%]="a.reussite"></span></span> }</td><td>{{ a.passages || '' }}</td><td>{{ a.redoublements || '' }}</td><td>{{ a.tauxPassage === null ? '' : a.tauxPassage + ' %' }}</td><td>{{ a.abandons || '' }}</td>
                </tr>
              } @empty { <tr><td colspan="8" class="text-muted">Aucune année avec des élèves.</td></tr> }</tbody>
            </table></div>
            <p class="text-muted small mb-0">« Ont la moyenne » compte la moyenne de l'année, d'après les bulletins publiés. Les passages viennent des décisions validées.</p>
          </div>
          <div class="carte-arrondie">
            <h6>À l'école et à l'examen</h6>
            @if (examens.length) {
              <p class="text-muted small"><span class="pastille"></span> Avaient la moyenne à l'école <span class="pastille serie-2 ms-3"></span> Admis à l'examen. Ce sont les mêmes élèves.</p>
              <div class="table-responsive"><table class="table table-generique align-middle mb-2">
                <thead><tr><th>Année</th><th>Examen</th><th>Présents</th><th>Admis</th><th>À l'école</th><th>À l'examen</th><th>Écart</th></tr></thead>
                <tbody>@for (e of examens; track $index) {
                  <tr>
                    <td><strong>{{ e.annee }}</strong></td><td>{{ e.examen }}</td><td>{{ e.presentes }}</td><td>{{ e.admis }}</td>
                    <td>@if (e.interne !== null) { {{ e.interne }} %<span class="jauge"><span [style.width.%]="e.interne"></span></span> }</td>
                    <td>@if (e.taux !== null) { {{ e.taux }} %<span class="jauge"><span class="serie-2" [style.width.%]="e.taux"></span></span> }</td>
                    <td>{{ ecart(e.interne, e.taux) }}</td>
                  </tr>
                }</tbody>
              </table></div>
              <p class="text-muted small mb-0">Un grand écart en moins veut dire que l'école note plus largement que l'examen.</p>
            } @else { <p class="text-muted mb-0">Aucun résultat d'examen enregistré. Ils se saisissent dans « Examens ».</p> }
          </div>
        } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss', './statistiques-ecole.scss'],
})
export class AnneesCompareesComponent implements OnInit {
  annees: AnneeResultatsDto[] | null = null;
  examens: (AnneeResultatsDto['examens'][number] & { annee: string })[] = [];
  erreur = '';

  constructor(private service: PilotageEcoleService) {}

  ngOnInit(): void {
    this.service.annees().subscribe({
      next: (annees) => {
        this.annees = [...annees].reverse();
        this.examens = this.annees.flatMap((a) => a.examens.map((e) => ({ ...e, annee: a.annee })));
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  ecart(interne: number | null, taux: number | null): string {
    if (interne === null || taux === null) return '';
    const n = taux - interne;
    return `${n > 0 ? '+' : ''}${n} ${Math.abs(n) > 1 ? 'points' : 'point'}`;
  }

  excel(): void {
    executer(this.service.anneesExcel(), (b) => telecharger(b, 'annees.xlsx'));
  }
}
