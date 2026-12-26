import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { LIBELLES_MODE, LIBELLES_REMISE, MonCompteDto, etatEcheance, sortie } from './finances.model';
import { FinancesService } from './finances.service';

/** Ce que l'étudiant doit, ce qu'il a payé et ses reçus (PR-20). */
@Component({
  selector: 'app-mes-paiements',
  imports: [DatePipe, DecimalPipe, FeatherModule],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style"><li class="breadcrumb-item"><h5 class="page-title m-b-0">Paiements</h5></li></ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        @for (m of comptes; track m.inscriptionId) {
          <div class="carte-arrondie mb-3">
            <div class="carte-arrondie__entete flex-wrap"><h6 class="mb-0">{{ m.formation }}, année {{ m.niveau }}</h6><span class="badge-annee">{{ m.annee }}</span></div>
            <p class="mb-1">Reste à payer : <strong>{{ m.compte.reste | number }} FCFA</strong>
              @if (m.compte.retard) { <span class="badge-statut badge-statut--rouge">dont {{ m.compte.retard | number }} FCFA en retard</span> }</p>
            <p class="text-muted">Frais {{ m.compte.frais | number }} FCFA, versé {{ m.compte.verse | number }} FCFA.@if (m.compte.avance) { Vous avez {{ m.compte.avance | number }} FCFA d'avance.}</p>
            @if (m.remises.length) {
              <h6>Bourses et remises</h6>
              <ul class="liste-taches mb-3">
                @for (r of m.remises; track $index) { <li><span>{{ typesRemise[r.type] }}@if (r.organisme) {, {{ r.organisme }}}</span><strong>{{ r.montant | number }} FCFA</strong></li> }
              </ul>
            }
            @if (m.echeances.length) {
              <h6>Échéances</h6>
              <ul class="liste-taches mb-3">
                @for (e of m.echeances; track $index) {
                  <li><span>{{ e.date | date: 'dd/MM/yyyy' }} : {{ e.montant | number }} FCFA
                    @if (e.regle > 0 && e.regle < e.montant) { <br><small class="text-muted">{{ e.regle | number }} FCFA déjà réglés</small> }</span>
                    <span [class]="etat(e).badge">{{ etat(e).libelle }}</span></li>
                }
              </ul>
            }
            <h6>Mes paiements</h6>
            <ul class="liste-taches">
              @for (o of m.operations; track o.id) {
                <li><span>{{ o.dateOperation | date: 'dd/MM/yyyy' }} :
                    @if (o.type === 'ANNULATION') { annulation d'un paiement } @else if (o.type === 'AVANCE_UTILISEE') { avance reportée sur une autre inscription } @else { {{ modes[o.mode] }} }
                    <br><small class="text-muted">{{ o.numero }}{{ o.annulation ? ', annulé' : '' }}</small></span>
                  <span class="text-nowrap"><strong>{{ sortie(o.type) ? '-' : '' }}{{ o.montant | number }} FCFA</strong>
                    @if (o.recu) { <button type="button" class="btn-icone" title="Télécharger le reçu" (click)="finances.telechargerMonRecu(m.inscriptionId, o.id, o.numero)"><i-feather name="download" class="icon-16"></i-feather></button> }</span></li>
              } @empty { <li class="text-muted">Aucun paiement enregistré.</li> }
            </ul>
          </div>
        } @empty {
          @if (comptes) { <div class="carte-arrondie text-muted">Aucune inscription.</div> }
          @else if (!erreur) { <div class="text-center py-4"><span class="spinner-border spinner-border-sm"></span></div> }
        }
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class MesPaiementsComponent implements OnInit {
  comptes: MonCompteDto[] | null = null;
  erreur = '';
  readonly modes = LIBELLES_MODE;
  readonly typesRemise = LIBELLES_REMISE;
  readonly etat = etatEcheance;
  readonly sortie = sortie;

  constructor(readonly finances: FinancesService) {}

  ngOnInit(): void {
    this.finances.mesPaiements().subscribe({ next: (c) => (this.comptes = c), error: (e: Error) => (this.erreur = e.message) });
  }
}
