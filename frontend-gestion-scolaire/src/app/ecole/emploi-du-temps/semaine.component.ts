import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { AnneeScolaireDto, CoursDto, EdtService, VersionEdtDto } from '@core';
import { GrilleSemaineComponent } from './grille-semaine.component';

type Vue = 'classe' | 'enseignant' | 'salle';

/** L'emploi du temps publié, par classe, enseignant ou salle. */
@Component({
  selector: 'app-edt-semaine',
  imports: [DatePipe, FormsModule, GrilleSemaineComponent],
  template: `
    <div class="carte-arrondie">
      @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
      @else if (!versions) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
      @else if (!version) { <p class="text-muted mb-0">Aucun emploi du temps n'est publié pour {{ annee.libelle }}.</p> }
      @else {
        <div class="d-flex flex-wrap align-items-end gap-2 mb-3">
          <div>
            <label class="form-label" for="vue">Voir par</label>
            <select id="vue" class="form-select champ-arrondi" [(ngModel)]="vue" (ngModelChange)="choix = ''; trier()">
              <option value="classe">Classe</option><option value="enseignant">Enseignant</option><option value="salle">Salle</option>
            </select>
          </div>
          <div>
            <label class="form-label" for="choix">{{ vue === 'classe' ? 'Classe' : vue === 'salle' ? 'Salle' : 'Enseignant' }}</label>
            <select id="choix" class="form-select champ-arrondi" [(ngModel)]="choix" (ngModelChange)="trier()">
              @for (o of options; track o.id) { <option [value]="o.id">{{ o.nom }}</option> }
            </select>
          </div>
          @if (publiees.length > 1) {
            <div>
              <label class="form-label" for="version">Version</label>
              <select id="version" class="form-select champ-arrondi" [ngModel]="version.id" (ngModelChange)="ouvrir($event)">
                @for (v of publiees; track v.id) { <option [value]="v.id">{{ v.version }}, depuis le {{ v.dateEffet | date: 'dd/MM/yyyy' }}{{ v.enVigueur ? ' (actuelle)' : '' }}</option> }
              </select>
            </div>
          }
          @if (version.enVigueur && choix) { <button type="button" class="btn-pill btn-pill--contour ms-auto" (click)="imprimer()">Imprimer</button> }
        </div>
        <p class="text-muted small">Version {{ version.version }}, appliquée depuis le {{ version.dateEffet | date: 'dd/MM/yyyy' }}@if (version.finEffet) { jusqu'au {{ version.finEffet | date: 'dd/MM/yyyy' }} }@if (version.publiePar) {, publiée par {{ version.publiePar }}}.</p>
        <app-grille-semaine [cours]="visibles" [vue]="vue"></app-grille-semaine>
      }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class SemaineComponent implements OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  versions: VersionEdtDto[] | null = null;
  version: VersionEdtDto | undefined;
  vue: Vue = 'classe';
  choix = '';
  options: { id: string; nom: string }[] = [];
  visibles: CoursDto[] = [];
  erreur = '';
  private cours: CoursDto[] = [];

  constructor(private service: EdtService, private route: ActivatedRoute) {}

  ngOnChanges(): void {
    this.versions = null;
    this.version = undefined;
    this.erreur = '';
    const demandee = this.route.snapshot.queryParamMap.get('classe');
    if (demandee) this.choix = demandee;
    this.service.versions(this.annee.id).subscribe({
      next: (v) => {
        this.versions = v;
        const choisie = v.find((x) => x.enVigueur) ?? this.publiees[0];
        if (choisie) this.ouvrir(choisie.id);
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get publiees(): VersionEdtDto[] {
    return (this.versions ?? []).filter((v) => v.statut !== 'PROJET');
  }

  ouvrir(id: string): void {
    this.version = this.versions?.find((v) => v.id === id);
    this.service.cours(id).subscribe({ next: (c) => { this.cours = c; this.trier(); }, error: (e: Error) => (this.erreur = e.message) });
  }

  trier(): void {
    const id = { classe: 'classeId', enseignant: 'enseignantId', salle: 'salleId' }[this.vue] as 'classeId' | 'enseignantId' | 'salleId';
    this.options = [...new Map(this.cours.map((c) => [c[id], c[this.vue]])).entries()].map(([i, nom]) => ({ id: i, nom })).sort((a, b) => a.nom.localeCompare(b.nom, 'fr', { numeric: true }));
    if (!this.options.some((o) => o.id === this.choix)) this.choix = this.options[0]?.id ?? '';
    this.visibles = this.cours.filter((c) => c[id] === this.choix);
  }

  imprimer(): void {
    this.service.montrerPdf(this.vue, this.choix, this.annee.id, this.options.find((o) => o.id === this.choix)?.nom ?? '');
  }
}
