import { DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { nommerGroupes } from '../planning/planning.model';
import { FicheEnseignantDto } from './vacations.model';

/** Heures prévues, faites, validées et approuvées, côte à côte (EF-ENS-05). */
@Component({
  selector: 'app-lignes-service',
  imports: [DecimalPipe],
  template: `
    <div class="table-responsive">
      <table class="table table-universite align-middle mb-0">
        <thead><tr><th>Cours</th><th>Groupes</th><th>Prévues</th><th>Faites</th><th>Validées</th><th>Approuvées</th></tr></thead>
        <tbody>
          @for (l of fiche.lignes; track l.ecCode + l.type) {
            <tr>
              <td><strong>{{ l.ecCode }}</strong> {{ l.ecIntitule }}@if (l.derogation) { <br><small class="text-muted">Dépassement autorisé : {{ l.derogation }}</small> }</td>
              <td>{{ nommer(l.type, l.groupes) }}</td>
              <td class="text-nowrap">{{ l.volumes.prevues | number }} h</td>
              <td class="text-nowrap">{{ l.volumes.faites | number }} h</td>
              <td class="text-nowrap">{{ l.volumes.validees | number }} h</td>
              <td class="text-nowrap">{{ l.volumes.approuvees | number }} h</td>
            </tr>
          } @empty { <tr><td colspan="6" class="text-center text-muted py-4">Aucun cours cette année.</td></tr> }
          @if (fiche.lignes.length > 1) {
            <tr>
              <td colspan="2"><strong>Total</strong></td>
              @let v = fiche.enseignant.volumes;
              <td class="text-nowrap"><strong>{{ v.prevues | number }} h</strong></td>
              <td class="text-nowrap"><strong>{{ v.faites | number }} h</strong></td>
              <td class="text-nowrap"><strong>{{ v.validees | number }} h</strong></td>
              <td class="text-nowrap"><strong>{{ v.approuvees | number }} h</strong></td>
            </tr>
          }
        </tbody>
      </table>
    </div>
    <p class="mb-0 mt-2">
      Service prévu : <strong>{{ fiche.enseignant.service | number }} h</strong>, dont <strong>{{ fiche.enseignant.serviceApprouve | number }} h</strong> approuvées.
      @if (fiche.enseignant.heuresDues) { Service dû : {{ fiche.enseignant.heuresDues }} h. }
      @if (fiche.enseignant.heuresMax !== null) {
        Charge maximale : {{ fiche.enseignant.heuresMax }} h.
        @if (fiche.enseignant.service > fiche.enseignant.heuresMax) { <span class="badge-statut badge-statut--rouge">Dépassée</span> }
      }
    </p>`,
  styleUrls: ['../universite.scss'],
})
export class LignesServiceComponent {
  @Input({ required: true }) fiche!: FicheEnseignantDto;
  readonly nommer = nommerGroupes;
}
