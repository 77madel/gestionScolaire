import { Component, Input, output } from '@angular/core';
import { CandidatsDto, ExamensEcoleService, executer } from '@core';

/** Élèves d'un examen organisé par l'école. */
@Component({
  selector: 'app-liste-blanc',
  template: `
    <div class="carte-arrondie">
      @if (donnees.nouveaux) { <div class="alert alert-info d-flex flex-wrap align-items-center gap-2">{{ donnees.nouveaux }} élève(s) de ces classes ne sont pas encore sur la liste.<button type="button" class="btn-pill btn-pill--plein" (click)="actualiser()">Les ajouter</button></div> }
      <p>{{ donnees.candidats.length }} élève(s).</p>
      <div class="table-responsive">
        <table class="table table-generique align-middle mb-0">
          <thead><tr><th>Élève</th><th>Classe</th></tr></thead>
          <tbody>
            @for (c of donnees.candidats; track c.id) { <tr><td><span class="eleve-cellule__nom">{{ c.prenom }} {{ c.nom }}</span><small class="d-block text-muted">{{ c.matricule }}</small></td><td>{{ c.classe }}</td></tr> }
            @empty { <tr><td colspan="2" class="text-center text-muted py-4">Aucun élève admis dans ces classes.</td></tr> }
          </tbody>
        </table>
      </div>
    </div>
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ListeBlancComponent {
  @Input({ required: true }) donnees!: CandidatsDto;
  readonly actualise = output<void>();

  constructor(private service: ExamensEcoleService) {}

  actualiser(): void {
    executer(this.service.actualiser(this.donnees.session.id), () => this.actualise.emit());
  }
}
