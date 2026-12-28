import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SecondeEpreuveDto } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

/** Épreuves confiées à l'enseignant connecté comme second correcteur ; rien ne s'affiche s'il n'en a pas. */
@Component({
  selector: 'app-secondes-corrections',
  imports: [DatePipe, RouterLink],
  template: `
    @if (epreuves.length) {
      <div class="carte-arrondie mb-3">
        <h6>Mes secondes corrections</h6>
        <ul class="liste-taches">
          @for (e of epreuves; track e.evaluationId) {
            <li><span><strong>{{ e.cours }}</strong>, {{ e.epreuve }} du {{ e.date | date: 'dd/MM/yyyy' }}<br>
              <small class="text-muted">{{ e.remplies }} sur {{ e.copies }} copie{{ e.copies > 1 ? 's' : '' }}</small></span>
              <a class="btn-pill btn-pill--plein" [routerLink]="['/ecole/evaluations/seconde-correction', e.evaluationId]">Ouvrir</a></li>
          }
        </ul>
      </div>
    }
  `,
  styleUrls: ['../universite.scss'],
})
export class SecondesCorrectionsComponent implements OnInit {
  epreuves: SecondeEpreuveDto[] = [];

  constructor(private service: EvaluationsService) {}

  ngOnInit(): void {
    // Sans connexion, la liste manque : les cours s'affichent quand même.
    this.service.mesSecondesCorrections().subscribe({ next: (e) => (this.epreuves = e), error: () => undefined });
  }
}
