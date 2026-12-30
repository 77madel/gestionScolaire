import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { finalize, forkJoin, of, switchMap } from 'rxjs';
import { AnneeScolaireService, FORMULAIRE, PassageEcoleService, PeriodeDto, PeriodeService, ReglagePassageDto, executer } from '@core';
import Swal from 'sweetalert2';
import { OngletsPassageComponent } from './onglets-passage.component';

/** Seuils du passage et vœux d'orientation : chaque école choisit les siens. */
@Component({
  selector: 'app-reglages-passage',
  imports: [FORMULAIRE, RouterLink, OngletsPassageComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Passage et orientation</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Réglages</li>
      </ul>
      <div class="section-body">
        <app-onglets-passage />
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @if (r; as x) {
          <form (ngSubmit)="enregistrer(x)">
            <div class="carte-arrondie mb-3">
              <h6>Passage en classe supérieure</h6>
              <p class="text-muted">La moyenne de l'année est celle des périodes suivies par l'élève. Seuils sur 20 : ils sont divisés par deux où l'on note sur 10. En classe d'examen, c'est le résultat officiel qui décide.</p>
              <div class="row g-3">
                <div class="col-md-3"><label class="form-label" for="passage">Passage à partir de *</label><input id="passage" name="passage" type="number" class="form-control champ-arrondi" required min="0" max="20" step="0.25" [(ngModel)]="x.seuilPassage"></div>
                <div class="col-md-3"><label class="form-label" for="conseil">Cas à examiner à partir de *</label><input id="conseil" name="conseil" type="number" class="form-control champ-arrondi" required min="0" [max]="x.seuilPassage" step="0.25" [(ngModel)]="x.seuilConseil"><small class="text-muted">En dessous, le redoublement est proposé.</small></div>
                <div class="col-md-3"><label class="form-label" for="alerte">Alerter après *</label><input id="alerte" name="alerte" type="number" class="form-control champ-arrondi" required min="1" max="10" step="1" [(ngModel)]="x.redoublementsMax"><small class="text-muted">redoublements.</small></div>
                @if (periodes.length) { <div class="col-md-3"><label class="form-label" for="finale">Dernière période de l'année</label><select id="finale" name="finale" class="form-select champ-arrondi" [(ngModel)]="finaleId">@for (p of periodes; track p.id) { <option [value]="p.id">{{ p.libelle }}</option> }</select></div> }
              </div>
            </div>
            <div class="carte-arrondie mb-3">
              <h6>Vœux d'orientation</h6>
              <p class="text-muted">Les familles écrivent leurs vœux dans leur espace quand la classe suivante a plusieurs séries.</p>
              <div class="row g-3">
                <div class="col-md-4"><label class="form-label" for="jusqua">Ouverts jusqu'au</label><input id="jusqua" name="jusqua" type="date" class="form-control champ-arrondi" [(ngModel)]="x.voeuxJusquAu"><small class="text-muted">Vide : les familles n'écrivent pas de vœux.</small></div>
                <div class="col-md-4"><label class="form-label" for="nombre">Nombre de vœux *</label><input id="nombre" name="nombre" type="number" class="form-control champ-arrondi" required min="1" max="6" step="1" [(ngModel)]="x.voeuxMax"></div>
              </div>
            </div>
            <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
          </form>
        } @else if (!erreur) { <div class="text-center py-5"><span class="spinner-border" role="status"></span></div> }
      </div>
    </section>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReglagesPassageComponent implements OnInit {
  r: ReglagePassageDto | null = null;
  periodes: PeriodeDto[] = [];
  finaleId = '';
  private finaleAvant = '';
  occupe = false;
  erreur = '';

  constructor(private service: PassageEcoleService, private annees: AnneeScolaireService, private periodesService: PeriodeService) {}

  ngOnInit(): void {
    forkJoin([this.service.reglages(), this.annees.findActive().pipe(switchMap((a) => this.periodesService.findByAnneeScolaire(a.id)))]).subscribe({
      next: ([r, p]) => {
        this.r = r;
        this.periodes = [...p].sort((a, b) => a.dateDebut.localeCompare(b.dateDebut));
        this.finaleAvant = this.periodes.find((x) => x.periodeFinale)?.id ?? '';
        this.finaleId = this.finaleAvant || (this.periodes.at(-1)?.id ?? '');
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  enregistrer(x: ReglagePassageDto): void {
    this.occupe = true;
    const finale = this.finaleId && this.finaleId !== this.finaleAvant ? this.periodesService.marquerFinale(this.finaleId) : of(null);
    executer(this.service.regler({ ...x, voeuxJusquAu: x.voeuxJusquAu || null }).pipe(switchMap((r) => forkJoin([of(r), finale])), finalize(() => (this.occupe = false))), ([r]) => {
      this.r = r;
      this.finaleAvant = this.finaleId;
      Swal.fire({ icon: 'success', title: 'Réglages enregistrés', timer: 1500, showConfirmButton: false });
    });
  }
}
