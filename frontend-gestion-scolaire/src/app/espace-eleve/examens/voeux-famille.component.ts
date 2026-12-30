import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { AVIS, FORMULAIRE, PassageEcoleService, VoeuDto, VoeuxFamilleDto, executer } from '@core';
import Swal from 'sweetalert2';

/** Vœux d'orientation de l'élève, tant que l'école les laisse ouverts. */
@Component({
  selector: 'app-voeux-famille',
  imports: [DatePipe, FORMULAIRE],
  template: `
    @if (d; as v) {
      <form class="carte-arrondie mb-3" (ngSubmit)="enregistrer(v)">
        <h6>Choix de la série, {{ v.niveauSuivant }}</h6>
        @if (v.ouvert) {
          <p class="text-muted">Classez les séries, la préférée d'abord. Vous pouvez changer jusqu'au {{ v.jusquAu | date: 'dd/MM/yyyy' }}. Le conseil de classe décide ensuite.</p>
          <div class="row g-3">
            @for (r of rangs; track r) {
              <div class="col-md-4"><label class="form-label" [for]="'v' + r">Vœu {{ r + 1 }}{{ r ? '' : ' *' }}</label><select class="form-select champ-arrondi" [id]="'v' + r" [name]="'v' + r" [required]="!r" [(ngModel)]="choix[r]"><option value="">{{ r ? 'Aucun' : 'Choisir' }}</option>
                @for (f of v.filieres; track f.filiereId) { <option [value]="f.filiereId" [disabled]="choix[r] !== f.filiereId && choix.includes(f.filiereId)">{{ f.filiere }}</option> }</select></div>
            }
          </div>
          <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe">Enregistrer</button>
        } @else if (v.voeux.length) {
          <ol class="mb-0">@for (x of v.voeux; track x.filiereId) { <li>{{ x.filiere }}@if (x.avis && x.avis !== 'EN_ATTENTE') { <span class="text-muted">, avis du conseil : {{ avis[x.avis].toLowerCase() }}</span> }</li> }</ol>
        } @else { <p class="text-muted mb-0">Les vœux sont fermés. Pour en donner un, parlez à l'école.</p> }
      </form>
    }
  `,
  styleUrls: ['../../ecole/_ui-ecole.scss'],
})
export class VoeuxFamilleComponent implements OnChanges {
  @Input({ required: true }) eleveId!: string;
  readonly avis = AVIS;
  d: VoeuxFamilleDto | null = null;
  choix: string[] = [];
  rangs: number[] = [];
  occupe = false;

  constructor(private service: PassageEcoleService) {}

  ngOnChanges(): void {
    const demande = this.eleveId;
    this.d = null;
    this.service.voeuxFamille(demande).subscribe({
      next: ([v]) => {
        if (demande !== this.eleveId || !v) return;
        this.rangs = Array.from({ length: Math.min(v.voeuxMax, v.filieres.length) }, (_, i) => i);
        this.choix = this.rangs.map((r) => v.voeux[r]?.filiereId ?? '');
        this.d = v;
      },
      error: () => undefined,
    });
  }

  enregistrer(v: VoeuxFamilleDto): void {
    this.occupe = true;
    const voeux: VoeuDto[] = this.choix.filter(Boolean).map((filiereId) => ({ filiereId, filiere: null, avis: null }));
    executer(this.service.ecrireVoeuxFamille(this.eleveId, voeux), () => {
      this.occupe = false;
      Swal.fire({ icon: 'success', title: 'Vœux enregistrés', text: `Vous pouvez les changer jusqu'au ${v.jusquAu.split('-').reverse().join('/')}.` });
    }, () => (this.occupe = false));
  }
}
