import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { EtatStatistiqueDto, PilotageEcoleService, executer, montrerDocument, telecharger } from '@core';

/** Les chiffres demandés par le CAP et l'académie : ceux d'une demande, ou l'école à une date. */
@Component({
  selector: 'app-etat-statistique',
  imports: [DatePipe],
  template: `
    @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
    @if (e; as e) {
      <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
        <h6 class="mb-0 me-auto">L'école au {{ e.au | date: 'dd/MM/yyyy' }}, année {{ e.annee }}</h6>
        <button type="button" class="btn-pill btn-pill--contour" (click)="fichier('pdf')">PDF à signer</button>
        <button type="button" class="btn-pill btn-pill--contour" (click)="fichier('excel')">Excel</button>
      </div>
      @if (!envoye && e.aVerifier.length) { <div class="a-verifier"><strong>À vérifier avant d'envoyer</strong><ul class="mb-0 ps-3">@for (v of e.aVerifier; track v) { <li>{{ v }}</li> }</ul></div> }
      <h6>Élèves par niveau</h6>
      <div class="table-responsive"><table class="table table-generique mb-4">
        <thead>
          <tr><th rowspan="2">Niveau</th><th rowspan="2">Classes</th><th colspan="3">Élèves</th><th colspan="2">Nouveaux</th><th colspan="2">Redoublants</th><th colspan="2">Abandons</th></tr>
          <tr><th>Garçons</th><th>Filles</th><th>Total</th><th>Garçons</th><th>Filles</th><th>Garçons</th><th>Filles</th><th>Garçons</th><th>Filles</th></tr>
        </thead>
        <tbody>
          @for (n of e.niveaux; track n.niveau) { <tr><td>{{ n.niveau }}</td><td>{{ n.classes }}</td><td>{{ n.garcons }}</td><td>{{ n.filles }}</td><td><strong>{{ n.garcons + n.filles }}</strong></td><td>{{ n.nouveauxGarcons }}</td><td>{{ n.nouvellesFilles }}</td><td>{{ n.redoublants }}</td><td>{{ n.redoublantes }}</td><td>{{ n.abandonsGarcons }}</td><td>{{ n.abandonsFilles }}</td></tr> }
          <tr class="fw-bold"><td>Total</td>@for (t of totaux; track $index) { <td>{{ t }}</td> }</tr>
        </tbody>
      </table></div>
      <h6>Élèves par âge</h6>
      <p class="text-muted small">Âge atteint au 31 décembre {{ e.anneeAge }}.</p>
      <div class="table-responsive"><table class="table table-generique mb-4">
        <thead><tr><th>Niveau</th><th></th>@for (a of e.ages.ages; track a) { <th>{{ a }} ans</th> }</tr></thead>
        <tbody>@for (n of e.ages.niveaux; track n.niveau) {
          <tr><td rowspan="2">{{ n.niveau }}</td><td>Garçons</td>@for (x of n.garcons; track $index) { <td>{{ x || '' }}</td> }</tr>
          <tr><td>Filles</td>@for (x of n.filles; track $index) { <td>{{ x || '' }}</td> }</tr>
        }</tbody>
      </table></div>
      <div class="row">
        <div class="col-lg-6"><h6>Statut des élèves</h6><table class="table table-generique mb-4"><thead><tr><th>Statut</th><th>Garçons</th><th>Filles</th></tr></thead><tbody>@for (s of e.statuts; track s.libelle) { <tr><td>{{ s.libelle }}</td><td>{{ s.garcons }}</td><td>{{ s.filles }}</td></tr> }</tbody></table></div>
        <div class="col-lg-6"><h6>Départs depuis la rentrée</h6>@if (e.departs.length) { <table class="table table-generique mb-4"><thead><tr><th>Motif</th><th>Garçons</th><th>Filles</th></tr></thead><tbody>@for (s of e.departs; track s.libelle) { <tr><td>{{ s.libelle }}</td><td>{{ s.garcons }}</td><td>{{ s.filles }}</td></tr> }</tbody></table> } @else { <p class="text-muted">Aucun départ.</p> }</div>
        <div class="col-lg-6"><h6>Personnel</h6><div class="table-responsive"><table class="table table-generique mb-0"><thead><tr><th>Personnel</th><th>Hommes</th><th>Femmes</th><th>Non précisé</th></tr></thead><tbody>@for (p of e.personnel; track p.libelle) { <tr><td>{{ p.libelle }}</td><td>{{ p.hommes || '' }}</td><td>{{ p.femmes || '' }}</td><td>{{ p.nonPrecise || '' }}</td></tr> }</tbody></table></div></div>
        <div class="col-lg-6"><h6>Diplômes des enseignants</h6><table class="table table-generique mb-0"><thead><tr><th>Diplôme</th><th>Nombre</th></tr></thead><tbody>@for (d of e.diplomes; track d.libelle) { <tr><td>{{ d.libelle }}</td><td>{{ d.nombre }}</td></tr> }</tbody></table></div>
      </div>
    } @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
  `,
  styleUrls: ['../_ui-ecole.scss', './statistiques-ecole.scss'],
})
export class EtatStatistiqueComponent implements OnChanges {
  @Input({ required: true }) quoi!: string | { anneeId: string; au: string };
  /** Déjà parti : les chiffres ne changent plus. */
  @Input() envoye = false;
  e: EtatStatistiqueDto | null = null;
  totaux: number[] = [];
  erreur = '';

  constructor(private service: PilotageEcoleService) {}

  ngOnChanges(): void {
    this.e = null;
    this.erreur = '';
    this.service.etat(this.quoi).subscribe({
      next: (e) => {
        this.e = e;
        this.totaux = e.niveaux
          .map((n) => [n.classes, n.garcons, n.filles, n.garcons + n.filles, n.nouveauxGarcons, n.nouvellesFilles, n.redoublants, n.redoublantes, n.abandonsGarcons, n.abandonsFilles])
          .reduce((a, b) => a.map((x, i) => x + b[i]), Array<number>(10).fill(0));
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  fichier(format: 'pdf' | 'excel'): void {
    const nom = `etat-${this.e!.au}`;
    executer(this.service.etatFichier(this.quoi, format), (b) => (format === 'pdf' ? montrerDocument(b, `${nom}.pdf`) : telecharger(b, `${nom}.xlsx`)));
  }
}
