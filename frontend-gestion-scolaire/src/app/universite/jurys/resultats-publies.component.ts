import { DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { DECISIONS, MonResultatDto, UES_JUGEES, nomSession } from './jurys.model';

/** Résultats publiés par les jurys, pour l'étudiant ou pour son garant. */
@Component({
  selector: 'app-resultats-publies',
  imports: [DecimalPipe],
  template: `
    @for (r of resultats; track $index) {
      <div class="carte-arrondie mb-3">
        <div class="d-flex flex-wrap align-items-center gap-2"><h6 class="mb-0">Semestre {{ r.semestre }}, {{ nomSession(r.session).toLowerCase() }} <small class="text-muted">{{ r.annee }}</small></h6>
          <span [class]="decisions[r.decision].badge + ' ms-auto'">{{ decisions[r.decision].libelle }}</span></div>
        <p class="my-2">Moyenne <strong>{{ r.resultat.moyenne | number: '1.2-2' }}</strong>, {{ r.resultat.creditsAcquis }} crédits sur {{ r.resultat.credits }}.</p>
        <ul class="liste-taches">
          @for (ue of r.resultat.ues; track ue.ueId) {
            <li><span><strong>{{ ue.intitule }}</strong>&ngsp;<small class="text-muted">{{ ue.code }}, {{ ue.credits }} crédits, {{ jugees[ue.etat] }}</small>
              @for (ec of ue.ecs; track ec.ecId) { <br><small>{{ ec.intitule }} : {{ ec.moyenne | number: '1.2-2' }}</small> }</span>
              <strong>{{ ue.moyenne | number: '1.2-2' }}</strong></li>
          }
        </ul>
      </div>
    }
  `,
  styleUrls: ['../universite.scss'],
})
export class ResultatsPubliesComponent {
  @Input({ required: true }) resultats: MonResultatDto[] = [];
  readonly decisions = DECISIONS;
  readonly jugees = UES_JUGEES;
  readonly nomSession = nomSession;
}
