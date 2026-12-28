import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { finalize } from 'rxjs';
import { JOURS_SEMAINE, PropositionDemandeDto, PropositionDto } from './planning.model';
import { PlanningService } from './planning.service';

/** Demande une proposition d'emploi du temps pour le semestre, puis dit ce qui n'a pas trouvé de place (EF-EDT-06). */
@Component({
  selector: 'app-proposition-planning',
  imports: [FormsModule],
  templateUrl: './proposition-planning.component.html',
  styleUrls: ['../universite.scss'],
})
export class PropositionPlanningComponent {
  @Input({ required: true }) anneeId = '';
  @Input({ required: true }) formationId = '';
  @Input({ required: true }) semestre = 1;
  @Output() placees = new EventEmitter<void>();
  @Output() fermer = new EventEmitter<void>();

  demande: PropositionDemandeDto = { jours: [1, 2, 3, 4, 5], heureDebut: '08:00', heureFin: '18:00', pauseDebut: '12:00', pauseFin: '14:00', duree: 120 };
  resultat: PropositionDto | null = null;
  enCours = false;
  erreur = '';
  readonly jours = JOURS_SEMAINE.map((nom, i) => ({ nom, numero: i + 1 }));
  readonly durees = [60, 90, 120, 180, 240].map((minutes) => ({ minutes, libelle: `${Math.floor(minutes / 60)} h${minutes % 60 ? ' ' + (minutes % 60) : ''}` }));

  constructor(private service: PlanningService) {}

  basculer(jour: number): void {
    const jours = this.demande.jours;
    this.demande.jours = jours.includes(jour) ? jours.filter((j) => j !== jour) : [...jours, jour];
  }

  envoyer(): void {
    this.enCours = true;
    this.erreur = '';
    const { pauseDebut, pauseFin, ...reste } = this.demande;
    const pause = !!pauseDebut && !!pauseFin;
    this.service
      .proposer(this.anneeId, this.formationId, this.semestre, { ...reste, pauseDebut: pause ? pauseDebut : null, pauseFin: pause ? pauseFin : null })
      .pipe(finalize(() => (this.enCours = false)))
      .subscribe({
        next: (r) => {
          this.resultat = r;
          this.placees.emit();
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }
}
