import { DecimalPipe } from '@angular/common';
import { Component, Input, OnInit, output } from '@angular/core';
import { ExamensEcoleService, FORMULAIRE, LigneResultatDto, ResultatsBlancDto, SessionExamenDto, confirmer, executer } from '@core';
import { SaisieCopiesComponent } from './saisie-copies.component';

/** Avancement des corrections, puis résultats et statistiques une fois l'anonymat levé. */
@Component({
  selector: 'app-resultats-blanc',
  imports: [DecimalPipe, FORMULAIRE, SaisieCopiesComponent],
  template: `
    @if (epreuve) { <app-saisie-copies class="d-block mb-3" [epreuve]="epreuve" (fermer)="epreuve = ''; charger()" /> }
    @else if (r) {
      <div class="carte-arrondie mb-3">
        <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
          @if (r.anonymatLeve) {
            <span class="me-auto">@if (r.moyenne !== null) { Moyenne de l'examen : <strong>{{ r.moyenne | number: '1.2-2' }} sur 20</strong>. {{ r.reussite | number: '1.0-0' }} % des élèves classés ont la moyenne. } @else { Aucun élève n'a toutes ses notes : personne n'est classé. }</span>
            <button type="button" class="btn-pill btn-pill--contour" (click)="excel()">Télécharger en Excel</button>
          } @else {
            <span class="me-auto">{{ r.notesSaisies }} note(s) sur {{ r.notesAttendues }}.</span>
            <button type="button" class="btn-pill btn-pill--plein" [disabled]="occupe || !r.notesSaisies" (click)="lever()">Lever l'anonymat et donner les résultats</button>
          }
        </div>
        <div class="table-responsive">
          <table class="table table-generique align-middle mb-0">
            <thead><tr><th>Épreuve</th><th>Copies</th><th>Moyenne</th><th>De, à</th><th>Ont la moyenne</th><th></th></tr></thead>
            <tbody>
              @for (m of r.matieres; track m.epreuveId) {
                <tr><td><strong>{{ m.matiere }}</strong><small class="d-block text-muted">{{ m.pour }}</small></td>
                  <td>{{ m.presents }}@if (m.absents) { <small class="d-block text-muted">{{ m.absents }} absent(s)</small> }</td>
                  <td>@if (m.moyenne !== null) { {{ m.moyenne | number: '1.2-2' }} sur {{ m.bareme }} }</td><td class="text-nowrap">@if (m.min !== null) { {{ m.min | number: '1.0-2' }} à {{ m.max | number: '1.0-2' }} }</td><td>@if (m.reussite !== null) { {{ m.reussite | number: '1.0-0' }} % }</td>
                  <td class="text-end">@if (!r.anonymatLeve) { <button type="button" class="btn-pill btn-pill--contour" (click)="epreuve = m.epreuveId">Saisir les notes</button> }</td></tr>
              } @empty { <tr><td colspan="6" class="text-center text-muted py-4">Aucune épreuve prévue.</td></tr> }
            </tbody>
          </table>
        </div>
        <small class="text-muted">Ces notes ne comptent pas dans les bulletins.</small>
      </div>
      @if (r.anonymatLeve) {
        <div class="carte-arrondie">
          @if (classes.length > 1) {
            <select class="form-select champ-arrondi w-auto mb-3" aria-label="Classe" [ngModel]="classe" (ngModelChange)="classe = $event">@for (c of classes; track c) { <option [value]="c">{{ c }}</option> }</select>
          }
          <div class="table-responsive">
          <table class="table table-generique align-middle mb-0">
            <thead><tr><th>Rang</th><th>Élève</th>@for (i of colonnes; track i) { <th>{{ r.matieres[i].matiere }}</th> }<th>Moyenne</th></tr></thead>
            <tbody>
              @for (c of eleves; track c.eleveId) {
                <tr><td>{{ c.rang }}</td><td>{{ c.eleve }}</td>@for (i of colonnes; track i) { <td>{{ c.notes[i] }}</td> }<td><strong>{{ c.moyenne | number: '1.2-2' }}</strong>@if (c.moyenne === null) { <span class="text-muted">non classé</span> }</td></tr>
              }
            </tbody>
          </table>
        </div></div>
      }
    } @else { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ResultatsBlancComponent implements OnInit {
  @Input({ required: true }) session!: SessionExamenDto;
  readonly leve = output<void>();
  r: ResultatsBlancDto | null = null;
  epreuve = '';
  classe = '';
  occupe = false;

  constructor(private service: ExamensEcoleService) {}

  ngOnInit(): void {
    this.charger();
  }

  charger(): void {
    executer(this.service.resultats(this.session.id), (r) => this.recevoir(r));
  }

  private recevoir(r: ResultatsBlancDto): void {
    this.r = r;
    this.classe = this.classes.includes(this.classe) ? this.classe : this.classes[0] ?? '';
  }

  /** Une classe à la fois : d'autres niveaux n'ont pas passé les mêmes épreuves. Le rang est celui du niveau. */
  get classes(): string[] {
    return [...new Set(this.r?.candidats.map((c) => c.classe))].sort((a, b) => a.localeCompare(b, 'fr', { numeric: true }));
  }

  get eleves(): LigneResultatDto[] {
    return this.r?.candidats.filter((c) => c.classe === this.classe) ?? [];
  }

  get colonnes(): number[] {
    return (this.r?.matieres ?? []).map((_, i) => i).filter((i) => this.eleves.some((c) => c.notes[i]));
  }

  lever(): void {
    const r = this.r as ResultatsBlancDto, manque = r.notesAttendues - r.notesSaisies;
    confirmer("Lever l'anonymat ?", manque ? 'Lever quand même' : 'Lever', `${manque ? `Il manque ${manque} note(s) : ces élèves ne seront pas classés. ` : ''}Les notes ne changeront plus, et les familles verront les résultats.`).subscribe(() => {
      this.occupe = true;
      executer(this.service.leverAnonymat(this.session.id, manque > 0), (x) => {
        this.occupe = false;
        this.recevoir(x);
        this.leve.emit();
      }, () => (this.occupe = false));
    });
  }

  excel(): void {
    this.service.document(`${this.session.id}/resultats/excel`, this.session.libelle);
  }
}
