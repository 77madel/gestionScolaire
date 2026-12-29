import { Component, Input, OnInit, output } from '@angular/core';
import { AnneeScolaireDto, FORMULAIRE, StructureDto, VieClassesService, executer } from '@core';

/** Reprend les classes d'une autre année, sans les élèves. */
@Component({
  selector: 'app-copie-annee',
  imports: [FORMULAIRE],
  template: `
    <form class="carte-arrondie" (ngSubmit)="copier()">
      <h6>Copier vers {{ cible.libelle }}</h6>
      @if (resultat; as r) {
        <p>{{ r.classes }} classe(s), {{ r.affectations }} affectation(s), {{ r.tarifs }} tarif(s) et {{ r.disponibilites }} disponibilité(s) copiés.</p>
        @for (a of avertissements; track $index) { <p class="text-muted small mb-1">{{ a }}</p> }
        <button type="button" class="btn-pill btn-pill--plein mt-2" (click)="ferme.emit()">Fermer</button>
      } @else {
        <label class="form-label" for="source">Reprendre l'année *</label>
        <select id="source" name="source" class="form-select champ-arrondi mb-2" required [(ngModel)]="sourceId" (ngModelChange)="lire()">@for (a of sources; track a.id) { <option [value]="a.id">{{ a.libelle }}</option> }</select>
        @if (structure; as s) {
          <p class="mb-1">{{ s.classes }} classe(s), sans leurs élèves. Ce qui existe déjà en {{ cible.libelle }} ne change pas.</p>
          <label class="d-block"><input type="checkbox" name="affectations" [(ngModel)]="affectations" [disabled]="!s.affectations"> Les enseignants de chaque classe ({{ s.affectations }})</label>
          <label class="d-block"><input type="checkbox" name="disponibilites" [(ngModel)]="disponibilites" [disabled]="!s.disponibilites"> Les disponibilités des enseignants ({{ s.disponibilites }})</label>
          <label class="d-block mb-3"><input type="checkbox" name="tarifs" [(ngModel)]="tarifs" [disabled]="!s.tarifs"> Les tarifs ({{ s.tarifs }})</label>
          <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe || !s.classes">Copier</button>
        }
        <button type="button" class="btn-pill btn-pill--contour" (click)="ferme.emit()">Annuler</button>
      }
    </form>
  `,
  styleUrls: ['../../_ui-ecole.scss'],
})
export class CopieAnneeComponent implements OnInit {
  @Input({ required: true }) cible!: AnneeScolaireDto;
  @Input({ required: true }) annees: AnneeScolaireDto[] = [];
  readonly ferme = output<void>();
  sources: AnneeScolaireDto[] = [];
  sourceId = '';
  structure: StructureDto | null = null;
  affectations = true;
  disponibilites = true;
  tarifs = false;
  resultat: StructureDto | null = null;
  avertissements: string[] = [];
  occupe = false;

  constructor(private service: VieClassesService) {}

  ngOnInit(): void {
    this.sources = this.annees.filter((a) => a.id !== this.cible.id).sort((a, b) => b.dateDebut.localeCompare(a.dateDebut));
    // L'année juste avant, le plus souvent.
    this.sourceId = (this.sources.find((a) => a.dateDebut < this.cible.dateDebut) ?? this.sources[0])?.id ?? '';
    this.lire();
  }

  lire(): void {
    this.structure = null;
    executer(this.service.structure(this.sourceId), (s) => (this.structure = s));
  }

  copier(): void {
    const s = this.structure as StructureDto;
    this.occupe = true;
    executer(this.service.copier(this.cible.id, { sourceId: this.sourceId, affectations: this.affectations && !!s.affectations, disponibilites: this.disponibilites && !!s.disponibilites, tarifs: this.tarifs && !!s.tarifs }), (r) => {
      this.occupe = false;
      this.resultat = r.copie;
      this.avertissements = r.avertissements;
    }, () => (this.occupe = false));
  }
}
