import { Component, OnInit } from '@angular/core';
import Swal from 'sweetalert2';
import { FORMULAIRE, ReglageVieScolaireDto, VieScolaireService, executer } from '@core';
import { OngletsVieScolaireComponent } from './onglets-vie-scolaire.component';

@Component({
  selector: 'app-reglages-vie-scolaire',
  imports: [FORMULAIRE, OngletsVieScolaireComponent],
  template: `
    <section class="main-content">
      <app-onglets-vie-scolaire />
      <div class="section-body">
        @if (r; as r) {
          <form class="carte-arrondie" (ngSubmit)="enregistrer(r)">
            <h6>Signalements confidentiels</h6>
            <label class="form-label" for="referent">Personne qui les reçoit</label>
            <select id="referent" name="referent" class="form-select champ-arrondi large" [(ngModel)]="r.referentId"><option [ngValue]="null">Personne : les signalements sont fermés</option>@for (p of r.personnel; track p.id) { <option [ngValue]="p.id">{{ p.nom }}</option> }</select>
            <p class="text-muted small mt-1">Harcèlement ou violence : élèves, parents et personnel peuvent lui écrire. Elle seule lit ces messages, même la direction ne les voit pas. Si vous changez de personne, elle ne lira que les nouveaux.</p>
            <h6 class="mt-4">Discipline</h6>
            <div class="form-check mb-2"><input id="direction" name="direction" type="checkbox" class="form-check-input" [(ngModel)]="r.sanctionsParDirection"><label class="form-check-label" for="direction">La direction valide toutes les sanctions</label></div>
            <p class="text-muted small">Sans cela, elle valide seulement les exclusions et les renvois devant le conseil de discipline.</p>
            <label class="form-label" for="incidents">Proposer un élève au conseil de discipline à partir de (incidents dans la période)</label>
            <input id="incidents" name="incidents" type="number" min="1" max="50" step="1" required class="form-control champ-arrondi nombre" [(ngModel)]="r.incidentsConseil">
            <h6 class="mt-4">Contrats du personnel</h6>
            <label class="form-label" for="contrats">Prévenir avant la fin d'un contrat ou d'une pièce (jours)</label>
            <input id="contrats" name="contrats" type="number" min="1" max="365" step="1" required class="form-control champ-arrondi nombre" [(ngModel)]="r.alerteContratJours">
            <button type="submit" class="btn-pill btn-pill--plein mt-4" [disabled]="occupe">Enregistrer</button>
          </form>
        }
      </div>
    </section>
  `,
  styles: ['.nombre { max-width: 140px; } .large { max-width: 420px; }'],
  styleUrls: ['../_ui-ecole.scss'],
})
export class ReglagesVieScolaireComponent implements OnInit {
  r: ReglageVieScolaireDto | null = null;
  occupe = false;

  constructor(private service: VieScolaireService) {}

  ngOnInit(): void {
    executer(this.service.reglage(), (r) => (this.r = r));
  }

  enregistrer(r: ReglageVieScolaireDto): void {
    this.occupe = true;
    executer(this.service.regler(r), (n) => {
      this.r = n;
      this.occupe = false;
      Swal.fire({ icon: 'success', title: 'Réglages enregistrés', timer: 1500, showConfirmButton: false });
    }, () => (this.occupe = false));
  }
}
