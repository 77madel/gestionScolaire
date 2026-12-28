import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { CorrectionDto, STATUTS_CORRECTION, decrireNote, virgule } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Demandes de correction de notes verrouillées, avec leur historique (EF-EVA-09). */
@Component({
  selector: 'app-corrections-notes',
  imports: [DatePipe, RouterLink],
  template: `
    <section class="main-content">
      <ul class="breadcrumb breadcrumb-style">
        <li class="breadcrumb-item"><h5 class="page-title m-b-0">Corrections de notes</h5></li>
        <li class="breadcrumb-item bcrumb-1"><a routerLink="/dashboard/main"><i class="fas fa-home font-17"></i></a></li>
        <li class="breadcrumb-item">Évaluations</li>
      </ul>
      <div class="section-body">
        @if (erreur) { <div class="alert alert-danger">{{ erreur }}</div> }
        <div class="carte-arrondie">
          <p class="text-muted">Une note verrouillée ne change qu'ici. La personne qui demande ne peut pas décider elle-même.</p>
          <div class="table-responsive"><table class="table table-universite align-middle mb-0">
            <thead><tr><th>Étudiant</th><th>Épreuve</th><th>Note</th><th>Motif</th><th>Décision</th></tr></thead>
            <tbody>
              @for (c of corrections ?? []; track c.id) {
                <tr>
                  <td>{{ c.etudiant }}<br><small class="text-muted">{{ c.matricule }}</small></td>
                  <td><a [routerLink]="['/ecole/evaluations/notes', c.evaluationId]">{{ c.cours }}</a><br><small class="text-muted">{{ c.epreuve }}, sur {{ virgule(c.bareme) }}</small></td>
                  <td class="text-nowrap">{{ decrire(c.ancienEtat, c.ancienneValeur) }}&nbsp;<i class="fas fa-arrow-right font-13" aria-label="devient"></i>&nbsp;<strong>{{ decrire(c.nouvelEtat, c.nouvelleValeur) }}</strong></td>
                  <td>{{ c.motif }}<br><small class="text-muted">{{ c.demandeePar }}, le {{ c.demandeeLe | date: 'dd/MM/yyyy' }}</small></td>
                  <td class="text-nowrap">
                    @if (c.decidable) {
                      <button type="button" class="btn-pill btn-pill--plein me-1" (click)="accepter(c)">Accepter</button>
                      <button type="button" class="btn-pill btn-pill--contour" (click)="refuser(c)">Refuser</button>
                    } @else {
                      <span [class]="statuts[c.statut].badge">{{ statuts[c.statut].libelle }}</span>
                      @if (c.decideePar) { <br><small class="text-muted">{{ c.decideePar }}, le {{ c.decideeLe | date: 'dd/MM/yyyy' }}</small> }
                      @if (c.decisionMotif) { <br><small class="text-muted">{{ c.decisionMotif }}</small> }
                    }
                  </td>
                </tr>
              } @empty { <tr><td colspan="5" class="text-center text-muted py-4">
                @if (corrections) { Aucune correction demandée. } @else if (!erreur) { <span class="spinner-border spinner-border-sm"></span> }</td></tr> }
            </tbody>
          </table></div>
        </div>
      </div>
    </section>
  `,
  styleUrls: ['../universite.scss'],
})
export class CorrectionsNotesComponent implements OnInit {
  corrections: CorrectionDto[] | null = null;
  erreur = '';
  readonly statuts = STATUTS_CORRECTION;
  readonly decrire = decrireNote;
  readonly virgule = virgule;

  constructor(private service: EvaluationsService) {}

  ngOnInit(): void {
    this.service.corrections().subscribe({ next: (c) => (this.corrections = c), error: (e: Error) => (this.erreur = e.message) });
  }

  accepter(c: CorrectionDto): void {
    executer(confirmer('Accepter cette correction ?', 'Accepter', `${c.etudiant} : la note devient ${decrireNote(c.nouvelEtat, c.nouvelleValeur)}.`)
      .pipe(switchMap(() => this.service.deciderCorrection(c.id, true, null))), () => this.ngOnInit());
  }

  refuser(c: CorrectionDto): void {
    executer(demanderTexte('Pourquoi refuser cette correction ?', 'Refuser', 500).pipe(switchMap((motif) => this.service.deciderCorrection(c.id, false, motif))),
      () => this.ngOnInit());
  }
}
