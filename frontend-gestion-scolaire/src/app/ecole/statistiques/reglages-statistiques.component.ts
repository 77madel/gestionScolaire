import { Component, OnInit } from '@angular/core';
import Swal from 'sweetalert2';
import { FORMULAIRE, PilotageEcoleService, executer } from '@core';
import { OngletsStatistiquesComponent } from './onglets-statistiques.component';

@Component({
  selector: 'app-reglages-statistiques',
  imports: [FORMULAIRE, OngletsStatistiquesComponent],
  template: `
    <section class="main-content">
      <app-onglets-statistiques />
      <div class="section-body">
        @if (jour !== null) {
          <form class="carte-arrondie" (ngSubmit)="enregistrer(jour)">
            <h6>Synthèse de la semaine</h6>
            <label class="form-label" for="jour">Jour où la direction la reçoit</label>
            <select id="jour" name="jour" class="form-select champ-arrondi choix" [(ngModel)]="jour"><option [ngValue]="0">Jamais</option>@for (j of jours; track j) { <option [ngValue]="$index + 1">{{ j }}</option> }</select>
            <p class="text-muted small mt-1">Un message le matin, avec les absences de la semaine et ce qui reste à traiter. La page à imprimer se trouve dans le tableau de bord.</p>
            <button type="submit" class="btn-pill btn-pill--plein mt-3" [disabled]="occupe">Enregistrer</button>
          </form>
        }
      </div>
    </section>
  `,
  styles: ['.choix { max-width: 260px; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReglagesStatistiquesComponent implements OnInit {
  readonly jours = ['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche'];
  jour: number | null = null;
  occupe = false;

  constructor(private service: PilotageEcoleService) {}

  ngOnInit(): void {
    executer(this.service.reglages(), (r) => (this.jour = r.jourSynthese));
  }

  enregistrer(jour: number): void {
    this.occupe = true;
    executer(this.service.regler(jour), () => {
      this.occupe = false;
      Swal.fire({ icon: 'success', title: 'Réglages enregistrés', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}
