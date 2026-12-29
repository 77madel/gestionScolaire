import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AbsencesEcoleService, FORMULAIRE, ReglageAbsenceDto, executer } from '@core';
import Swal from 'sweetalert2';
import { OngletsAbsencesComponent } from './onglets-absences.component';

/** Appel, messages et alertes : chaque automatisme se règle ou s'arrête. */
@Component({
  selector: 'app-reglages-absences',
  imports: [FORMULAIRE, RouterLink, OngletsAbsencesComponent],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Absences</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Réglages</li>
      </ul>
      <div class="section-body">
        <app-onglets-absences />
        @if (r; as r) {
          <form class="carte-arrondie" (ngSubmit)="enregistrer(r)">
            <h6>Messages aux familles</h6>
            <div class="form-check mb-2"><input class="form-check-input" type="checkbox" id="messages" name="messages" [(ngModel)]="r.messagesActifs"><label class="form-check-label" for="messages">Prévenir la famille quand un élève est absent</label></div>
            @if (r.messagesActifs) {
              <div class="form-check mb-2"><input class="form-check-input" type="checkbox" id="retards" name="retards" [(ngModel)]="r.messagesRetard"><label class="form-check-label" for="retards">Prévenir aussi pour un retard</label></div>
              <label class="form-label" for="delai">Attendre avant d'envoyer, pour corriger une erreur (minutes)</label>
              <input id="delai" type="number" min="0" max="240" step="1" required class="form-control champ-arrondi nombre" name="delai" [(ngModel)]="r.delaiCorrection">
            }
            <h6 class="mt-4">Appel</h6>
            <div class="form-check mb-2"><input class="form-check-input" type="checkbox" id="demi" name="demi" [(ngModel)]="r.demiJourneeCycle1"><label class="form-check-label" for="demi">Au premier cycle (1re à 6e année), un seul appel le matin et un l'après-midi</label></div>
            <div class="form-check mb-2"><input class="form-check-input" type="checkbox" id="rappels" name="rappels" [(ngModel)]="r.rappelsActifs"><label class="form-check-label" for="rappels">Rappeler un appel oublié</label></div>
            @if (r.rappelsActifs) {
              <div class="d-flex flex-wrap gap-3">
                <div><label class="form-label" for="rappel">À l'enseignant, après (minutes)</label><input id="rappel" type="number" min="5" max="120" step="1" required class="form-control champ-arrondi nombre" name="rappel" [(ngModel)]="r.rappelMinutes"></div>
                <div><label class="form-label" for="signal">Puis à la surveillance, après (minutes)</label><input id="signal" type="number" [min]="r.rappelMinutes" max="240" step="1" required class="form-control champ-arrondi nombre" name="signal" [(ngModel)]="r.signalementMinutes"></div>
              </div>
            }
            <h6 class="mt-4">Risque de décrochage</h6>
            <p class="text-muted small">Chaque lundi, la surveillance et le professeur principal reçoivent la liste des élèves qui dépassent une de ces limites.</p>
            <div class="d-flex flex-wrap gap-3">
              <div><label class="form-label" for="absences">Absences non justifiées en 30 jours</label><input id="absences" type="number" min="1" max="100" step="1" required class="form-control champ-arrondi nombre" name="absences" [(ngModel)]="r.decrochageAbsences"></div>
              <div><label class="form-label" for="baisse">Points perdus d'un bulletin à l'autre</label><input id="baisse" type="number" min="1" max="20" step="1" required class="form-control champ-arrondi nombre" name="baisse" [(ngModel)]="r.decrochageBaisse"></div>
            </div>
            <p class="text-muted small mt-4">Le nombre d'absences qui déclenche une lettre se règle dans les paramètres de l'établissement. Les jours fériés et les congés se règlent dans <a routerLink="/ecole/periodes">Périodes</a>.</p>
            <button type="submit" class="btn-pill btn-pill--plein" [disabled]="occupe">Enregistrer</button>
          </form>
        }
      </div>
    </section>
  `,
  styles: ['.nombre { max-width: 140px; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReglagesAbsencesComponent implements OnInit {
  r: ReglageAbsenceDto | null = null;
  occupe = false;

  constructor(private service: AbsencesEcoleService) {}

  ngOnInit(): void {
    executer(this.service.reglage(), (r) => (this.r = r));
  }

  enregistrer(r: ReglageAbsenceDto): void {
    this.occupe = true;
    executer(this.service.regler(r), (n) => {
      this.r = n;
      this.occupe = false;
      Swal.fire({ icon: 'success', title: 'Réglages enregistrés', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}
