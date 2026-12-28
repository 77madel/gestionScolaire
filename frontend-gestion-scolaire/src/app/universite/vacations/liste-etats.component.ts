import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LIBELLES_MODE } from '../finances/finances.model';
import { EtatVacationDto, STATUTS_ETAT } from './vacations.model';
import { VacationsService } from './vacations.service';

/** États de vacation : ceux d'une année, d'un enseignant, ou les siens. */
@Component({
  selector: 'app-liste-etats',
  imports: [DatePipe, DecimalPipe, RouterLink],
  template: `
    <div class="table-responsive">
      <table class="table table-universite align-middle mb-0">
        <thead><tr><th>Numéro</th>@if (avecNom) { <th>Enseignant</th> }<th>Heures jusqu'au</th><th>Net à payer</th><th>État</th><th class="text-end">Document</th></tr></thead>
        <tbody>
          @for (e of etats; track e.id) {
            <tr>
              <td class="text-nowrap">@if (mien) { {{ e.numero }} } @else { <a [routerLink]="['/universite/etats-vacation', e.id]">{{ e.numero }}</a> }</td>
              @if (avecNom) { <td>{{ e.enseignant }}</td> }
              <td>{{ e.jusquAu | date: 'dd/MM/yyyy' }}</td>
              <td class="text-nowrap">{{ e.net | number }} FCFA@if (e.retenue) { <br><small class="text-muted">{{ e.brut | number }} moins {{ e.retenue | number }} de retenue</small> }</td>
              <td><span [class]="statuts[e.statut].badge">{{ statuts[e.statut].libelle }}</span>
                @if (e.statut === 'PAYE') { <br><small class="text-muted">Le {{ e.payeLe | date: 'dd/MM/yyyy' }}, {{ modes[e.mode!] }}{{ e.reference ? ' ' + e.reference : '' }}</small> }
                @if (e.motif) { <br><small class="text-muted">{{ e.motif }}</small> }</td>
              <td class="text-end"><button type="button" class="btn-pill btn-pill--contour" (click)="service.telechargerEtat(e, mien)">PDF</button></td>
            </tr>
          } @empty { <tr><td [attr.colspan]="avecNom ? 6 : 5" class="text-center text-muted py-4">Aucun état de vacation.</td></tr> }
        </tbody>
      </table>
    </div>`,
  styleUrls: ['../universite.scss'],
})
export class ListeEtatsComponent {
  @Input({ required: true }) etats!: EtatVacationDto[];
  @Input() avecNom = false;
  @Input() mien = false;
  readonly statuts = STATUTS_ETAT;
  readonly modes = LIBELLES_MODE;

  constructor(readonly service: VacationsService) {}
}
