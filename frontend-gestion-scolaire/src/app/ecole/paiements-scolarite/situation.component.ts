import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { FRAIS, SituationPaiementDto } from '@core';

/** Ce que doit une famille, ce qu'elle a payé et ce qui vient ; le même écran pour l'école et pour les parents. */
@Component({
  selector: 'app-situation',
  imports: [DatePipe, DecimalPipe],
  template: `
    @if (!situation.inscriptionId) {
      <p class="text-muted">Sans inscription cette année, ce que doit l'élève est inconnu.</p>
    } @else if (situation.grilleTarifaireAbsente) {
      <div class="alert alert-warning">{{ famille ? "L'école n'a pas encore fixé les frais de cette classe." : "Aucun tarif pour la classe de cet élève : ce qu'il doit est inconnu." }}</div>
    } @else {
      <div class="d-flex flex-wrap align-items-end gap-4 mb-2">
        <div><span class="text-muted d-block">Reste à payer</span><strong class="fs-3">{{ situation.resteAPayer | number }} FCFA</strong></div>
        <div><span class="text-muted d-block">Payé</span><strong class="fs-5">{{ situation.montantPayeTotal | number }} FCFA</strong></div>
        @if (situation.enRetard) {
          <div class="ms-auto text-end"><span class="badge-statut badge-statut--rouge">En retard de {{ situation.joursRetard }} jour{{ situation.joursRetard > 1 ? 's' : '' }}</span>
            <strong class="d-block mt-1">{{ situation.exigible | number }} FCFA attendus</strong></div>
        } @else {
          <span class="badge-statut badge-statut--vert ms-auto">{{ situation.resteAPayer ? 'À jour' : 'Tout est payé' }}</span>
        }
      </div>
      <div class="progress mb-3" role="progressbar" [attr.aria-valuenow]="situation.pourcentagePaye" aria-valuemin="0" aria-valuemax="100" aria-label="Part déjà payée">
        <div class="progress-bar bg-success" [style.width.%]="situation.pourcentagePaye"></div>
      </div>
    }
    @if (situation.postes.length) {
      <div class="table-responsive mb-3">
        <table class="table table-generique align-middle mb-0 postes">
          <thead><tr><th>Frais</th><th class="text-end">À payer</th><th class="text-end">Payé</th><th class="text-end">Reste</th></tr></thead>
          <tbody>
            @for (p of situation.postes; track p.type) {
              <tr>
                <td>{{ frais[p.type] }}</td>
                <td class="text-end">{{ p.du | number }} @if (p.reductions) { <small class="text-muted d-block">au lieu de {{ p.brut | number }}</small> }</td>
                <td class="text-end">{{ p.paye | number }}</td>
                <td class="text-end"><strong>{{ p.reste | number }}</strong></td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
    @if (situation.echeances.length) {
      <h6>Dates de paiement @if (situation.echeancierConvenu) { <span class="badge-statut badge-statut--bleu">Convenues avec la famille</span> }</h6>
      <ul class="list-unstyled mb-0">
        @for (e of situation.echeances; track $index) {
          <li class="d-flex flex-wrap align-items-center gap-2 py-1 border-bottom">
            <span class="echeance__date">{{ e.dateEcheance | date: 'dd/MM/yyyy' }}</span>
            <span class="flex-grow-1">{{ e.libelle }}</span>
            <span>{{ e.montant | number }} FCFA</span>
            @if (e.couverte) { <span class="badge-statut badge-statut--vert">Payé</span> }
            @else if (e.depassee) { <span class="badge-statut badge-statut--rouge">Manque {{ e.reste | number }}</span> }
            @else if (e.reste < e.montant) { <span class="badge-statut badge-statut--orange">Reste {{ e.reste | number }}</span> }
            @else { <span class="badge-statut badge-statut--gris">À venir</span> }
          </li>
        }
      </ul>
    }
  `,
  styleUrls: ['../_ui-ecole.scss'],
  styles: '.echeance__date { min-width: 90px; font-variant-numeric: tabular-nums; } .postes { min-width: 0 !important; } .postes th, .postes td { padding: 0.6rem 0.3rem !important; }',
})
export class SituationComponent {
  @Input({ required: true }) situation!: SituationPaiementDto;
  @Input() famille = false;
  readonly frais = FRAIS;
}
