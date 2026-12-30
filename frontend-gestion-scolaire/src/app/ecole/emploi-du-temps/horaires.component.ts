import { Component, OnInit } from '@angular/core';
import { switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { CYCLES, Cycle, EdtService, FORMULAIRE, GrilleDto, LIBELLES_CYCLE, VACATIONS, Vacation, confirmer, decouperPlages, executer, heure } from '@core';
import { PlagesComponent } from './plages.component';

/** Heures de cours de la semaine, pour toute l'école ou pour un cycle. */
@Component({
  selector: 'app-edt-horaires',
  imports: [FORMULAIRE, PlagesComponent],
  template: `
    @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
    <div class="row g-3">
      <div class="col-lg-4">
        <div class="carte-arrondie">
          <h6>Horaires de l'école</h6>
          @for (g of grilles; track $index) {
            <button type="button" class="resultat-eleve w-100 text-start" [class.fw-bold]="g === origine" (click)="ouvrir(g)"><span>{{ titre(g) }}<small class="d-block text-muted">Cours de {{ g.dureeMinutes }} minutes</small></span></button>
          }
          <hr>
          <p class="text-muted small">Un cycle ou une demi-journée peut avoir ses propres heures. Sinon, les horaires de toute l'école s'appliquent.</p>
          <label class="form-label" for="cycle">Pour</label>
          <select id="cycle" class="form-select champ-arrondi mb-2" [(ngModel)]="cycle"><option [ngValue]="null">Toute l'école</option>@for (c of cycles; track c) { <option [ngValue]="c">{{ libelles[c] }}</option> }</select>
          <label class="form-label" for="vacation">Présence des élèves</label>
          <select id="vacation" class="form-select champ-arrondi mb-2" [(ngModel)]="vacation">@for (v of vacations; track v.valeur) { <option [value]="v.valeur">{{ v.libelle }}</option> }</select>
          <button type="button" class="btn-pill btn-pill--contour" (click)="nouvelle()">Régler ces horaires</button>
        </div>
      </div>
      @if (grille; as g) {
        <div class="col-lg-8">
          <form class="carte-arrondie" (ngSubmit)="enregistrer()" [manque]="!g.plages.length && 'Ajoutez au moins une plage.'">
            <h6>{{ titre(g) }}</h6>
            <label class="form-label" for="duree">Durée d'un cours, en minutes *</label>
            <input id="duree" name="duree" type="number" step="1" min="20" max="240" required class="form-control champ-arrondi w-auto mb-2" [(ngModel)]="g.dureeMinutes">
            <app-plages [plages]="g.plages"></app-plages>
            <p class="text-muted small mt-2">{{ nombre }} cours par semaine.</p>
            <button type="submit" class="btn-pill btn-pill--plein me-2" [disabled]="occupe">Enregistrer</button>
            @if (g.id && (g.cycle || g.vacation !== 'JOURNEE')) { <button type="button" class="btn-pill btn-pill--contour" (click)="retirer(g)">Revenir aux horaires de l'école</button> }
          </form>
        </div>
      }
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class HorairesComponent implements OnInit {
  readonly vacations = VACATIONS;
  readonly cycles = CYCLES.filter((c) => c !== 'UNIVERSITE');
  readonly libelles = LIBELLES_CYCLE;
  grilles: GrilleDto[] = [];
  origine: GrilleDto | undefined;
  grille: GrilleDto | null = null;
  cycle: Cycle | null = null;
  vacation: Vacation = 'JOURNEE';
  occupe = false;
  erreur = '';

  constructor(private service: EdtService) {}

  ngOnInit(): void {
    this.service.horaires().subscribe({ next: (g) => this.montrer(g), error: (e: Error) => (this.erreur = e.message) });
  }

  get nombre(): number {
    return this.grille ? decouperPlages(this.grille.plages.filter((p) => p.debut && p.fin), this.grille.dureeMinutes ?? 0).length : 0;
  }

  titre(g: GrilleDto): string {
    const v = g.vacation === 'JOURNEE' ? '' : `, ${VACATIONS.find((x) => x.valeur === g.vacation)?.libelle.toLowerCase()}`;
    return (g.cycle ? LIBELLES_CYCLE[g.cycle] : "Toute l'école") + v;
  }

  ouvrir(g: GrilleDto): void {
    this.origine = g;
    this.grille = { ...g, plages: g.plages.map((p) => ({ ...p, debut: heure(p.debut), fin: heure(p.fin) })) };
  }

  /** Part des horaires de l'école, à adapter. */
  nouvelle(): void {
    const connue = this.grilles.find((g) => g.cycle === this.cycle && g.vacation === this.vacation);
    if (connue) return this.ouvrir(connue);
    const base = this.grilles.find((g) => !g.cycle && g.vacation === 'JOURNEE') ?? this.grilles[0];
    this.ouvrir({ ...base, id: null, cycle: this.cycle, vacation: this.vacation, plages: base.plages.filter((p) => this.vacation === 'JOURNEE' || (this.vacation === 'MATIN') === p.debut < '13:00') });
    this.origine = undefined;
  }

  enregistrer(): void {
    const g = this.grille as GrilleDto;
    this.occupe = true;
    executer(this.service.regler(g), (r) => {
      this.occupe = false;
      this.montrer(r, g);
      Swal.fire({ icon: 'success', title: 'Horaires enregistrés', text: "L'emploi du temps publié ne change pas : préparez une nouvelle version pour les appliquer." });
    }, () => (this.occupe = false));
  }

  retirer(g: GrilleDto): void {
    executer(confirmer("Revenir aux horaires de l'école ?", 'Revenir').pipe(switchMap(() => this.service.retirerHoraires(g.id as string)), switchMap(() => this.service.horaires())), (r) => this.montrer(r));
  }

  private montrer(grilles: GrilleDto[], choisie?: GrilleDto): void {
    this.grilles = grilles;
    this.ouvrir(grilles.find((g) => g.cycle === choisie?.cycle && g.vacation === choisie?.vacation) ?? grilles[0]);
  }
}
