import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { LIBELLES_MODE, LigneCaisseDto, sortie } from './finances.model';

/** Opérations d'une caisse, dans l'ordre. */
@Component({
  selector: 'app-lignes-caisse',
  imports: [DatePipe, DecimalPipe],
  template: `
    <div class="table-responsive">
      <table class="table table-universite align-middle mb-0">
        <thead><tr><th>Heure</th><th>Numéro</th><th>Étudiant</th><th>Moyen</th><th class="text-end">Montant</th></tr></thead>
        <tbody>
          @for (l of lignes; track l.numero) {
            <tr><td>{{ l.heure | date: 'HH:mm' }}</td><td class="text-nowrap">{{ l.numero }}</td><td>{{ l.etudiant }}</td>
              <td>{{ l.type === 'ANNULATION' ? 'Annulation, ' : '' }}{{ modes[l.mode] }}@if (l.reference) {, {{ l.reference }}}</td>
              <td class="text-end text-nowrap" [class.text-danger]="sortie(l.type)">{{ sortie(l.type) ? '-' : '' }}{{ l.montant | number }} FCFA</td></tr>
          } @empty { <tr><td colspan="5" class="text-center text-muted py-3">Aucune opération.</td></tr> }
        </tbody>
      </table>
    </div>
  `,
  styleUrls: ['../universite.scss'],
})
export class LignesCaisseComponent {
  @Input({ required: true }) lignes: LigneCaisseDto[] = [];
  readonly modes = LIBELLES_MODE;
  readonly sortie = sortie;
}
