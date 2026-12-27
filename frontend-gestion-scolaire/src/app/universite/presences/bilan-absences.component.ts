import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, Input } from '@angular/core';
import { heure } from '../planning/planning.model';
import { AbsenceDto, MesAbsencesDto, NIVEAUX_ASSIDUITE } from './presences.model';

/** Assiduité par cours, absences et retards, pour l'étudiant ou pour son garant. */
@Component({
  selector: 'app-bilan-absences',
  imports: [DatePipe, DecimalPipe],
  template: `
    <div class="carte-arrondie mb-3">
      <h6>Assiduité par cours</h6>
      @if (donnees.reglage.seuilExclusion) { <p class="text-muted">L'exclusion de l'examen d'un cours est prévue quand les absences non justifiées atteignent {{ donnees.reglage.seuilExclusion }} % de ses heures.</p> }
      <ul class="liste-taches">
        @for (c of donnees.cours; track c.ecId) {
          <li><span>{{ c.intitule }}<br><small class="text-muted">{{ c.heures.nonJustifiees | number: '1.0-1' }} h d'absence non justifiées, {{ c.heures.justifiees | number: '1.0-1' }} h justifiées, sur {{ c.heuresPrevues }} h prévues</small></span>
            <span class="text-end">@if (c.heures.taux !== null) { <strong>{{ c.heures.taux }} %</strong> de présence }
              @if (c.niveau !== 'NORMAL') { <br><span [class]="niveaux[c.niveau].badge">{{ niveaux[c.niveau].libelle }}</span> }</span></li>
        } @empty { <li class="text-muted">Aucun appel enregistré pour l'instant.</li> }
      </ul>
    </div>

    <div class="carte-arrondie">
      <h6>Absences et retards</h6>
      <ul class="liste-taches">
        @for (a of donnees.absences; track a.seanceId) {
          @let e = etat(a);
          <li><span>{{ a.ec }}<br><small class="text-muted">{{ a.debut | date: 'EEEE d MMMM' }}, de {{ heure(a.debut) }} à {{ heure(a.fin) }}</small></span><span [class]="e.badge">{{ e.libelle }}</span></li>
        } @empty { <li class="text-muted">Aucune absence, aucun retardonnees.</li> }
      </ul>
    </div>
  `,
  styleUrls: ['../universite.scss'],
})
export class BilanAbsencesComponent {
  @Input({ required: true }) donnees!: MesAbsencesDto;
  readonly heure = heure;
  readonly niveaux = NIVEAUX_ASSIDUITE;

  etat(a: AbsenceDto): { libelle: string; badge: string } {
    if (a.statut === 'RETARD') return { libelle: a.minutesRetard ? `Retard de ${a.minutesRetard} min` : 'Retard', badge: 'badge-statut badge-statut--orange' };
    return a.justifiee ? { libelle: 'Absence justifiée', badge: 'badge-statut badge-statut--vert' } : { libelle: 'Absence non justifiée', badge: 'badge-statut badge-statut--rouge' };
  }
}
