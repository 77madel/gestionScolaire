import { Component, Input, OnInit, output } from '@angular/core';
import { CopiesDto, ExamensEcoleService, FORMULAIRE, confirmer, executer } from '@core';
import Swal from 'sweetalert2';

/** Notes d'une épreuve, copie par copie : seul le code écrit sur la copie est montré. */
@Component({
  selector: 'app-saisie-copies',
  imports: [FORMULAIRE],
  template: `
    <div class="carte-arrondie">
      @if (d; as x) {
        <h6>{{ x.matiere }}, {{ x.session }}</h6>
        @if (x.rendueLe) { <div class="alert alert-info">Ces notes sont rendues.@if (!enseignant) { Vous pouvez encore corriger une erreur tant que l'anonymat n'est pas levé. }</div> }
        <form (ngSubmit)="enregistrer()">
          <p class="text-muted">Cherchez le code écrit sur la copie. Notes sur {{ x.bareme }}, {{ faites }} copie(s) sur {{ x.copies.length }}.</p>
          <div class="row g-2">
            @for (c of x.copies; track c.code) {
              <div class="col-12 col-sm-6 col-xl-4"><div class="d-flex align-items-center gap-2 border rounded p-2">
                <label class="fw-bold font-monospace mb-0" [for]="'n' + c.code">{{ c.code }}</label>
                <input type="number" class="form-control form-control-sm" min="0" [max]="x.bareme" step="0.25" [id]="'n' + c.code" [name]="'n' + c.code" [disabled]="ferme || c.absent" [(ngModel)]="c.valeur">
                <div class="form-check mb-0 flex-shrink-0"><input type="checkbox" class="form-check-input" [id]="'a' + c.code" [name]="'a' + c.code" [disabled]="ferme" [(ngModel)]="c.absent" (ngModelChange)="c.valeur = null"><label class="form-check-label" [for]="'a' + c.code">abs.</label></div>
              </div></div>
            } @empty { <p class="text-muted">Aucune copie : placez d'abord les élèves.</p> }
          </div>
          <div class="d-flex flex-wrap gap-2 mt-3">
            @if (!ferme && x.copies.length) { <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button> }
            @if (enseignant && !ferme && x.copies.length) { <button type="button" class="btn-pill btn-pill--contour" [disabled]="occupe || faites < x.copies.length" (click)="rendre()">Rendre les notes</button> }
            <button type="button" class="btn-pill btn-pill--contour" (click)="fermer.emit()">Fermer</button>
          </div>
        </form>
      } @else { <div class="text-center py-4"><span class="spinner-border spinner-border-sm" role="status"></span></div> }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class SaisieCopiesComponent implements OnInit {
  @Input({ required: true }) epreuve!: string;
  @Input() enseignant = false;
  readonly fermer = output<void>();
  d: CopiesDto | null = null;
  occupe = false;

  constructor(private service: ExamensEcoleService) {}

  ngOnInit(): void {
    executer(this.service.copies(this.epreuve, this.enseignant), (d) => (this.d = d), () => this.fermer.emit());
  }

  /** Une fois rendues, l'enseignant ne les change plus. */
  get ferme(): boolean {
    return this.enseignant && !!this.d?.rendueLe;
  }

  get faites(): number {
    return this.d?.copies.filter((c) => c.absent || c.valeur !== null).length ?? 0;
  }

  enregistrer(ensuite?: () => void): void {
    this.occupe = true;
    executer(this.service.noter(this.epreuve, this.enseignant, (this.d as CopiesDto).copies), (d) => {
      this.occupe = false;
      this.d = d;
      if (ensuite) ensuite();
      else Swal.fire({ icon: 'success', title: 'Notes enregistrées', timer: 1300, showConfirmButton: false });
    }, () => (this.occupe = false));
  }

  rendre(): void {
    confirmer('Rendre les notes ?', 'Rendre', 'Vous ne pourrez plus les changer.').subscribe(() =>
      this.enregistrer(() => executer(this.service.rendre(this.epreuve), () => {
        Swal.fire({ icon: 'success', title: 'Notes rendues', timer: 1300, showConfirmButton: false });
        this.fermer.emit();
      }))
    );
  }
}
