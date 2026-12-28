import { DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { REPONSES, ResultatCoursDto } from './avis.model';

/** Détail des réponses d'un cours : moyennes, répartition et commentaires. */
@Component({
  selector: 'app-resultat-cours',
  imports: [DecimalPipe],
  template: `
    @if (cours.questions; as questions) {
      <div class="table-responsive">
        <table class="table table-universite align-middle mb-2">
          <thead><tr><th>Question</th><th>Moyenne sur 5</th>@for (r of reponses; track r) { <th class="text-center"><small>{{ r }}</small></th> }</tr></thead>
          <tbody>
            @for (q of questions; track $index) {
              <tr><td>{{ q.question }}</td><td><strong>{{ q.moyenne | number: '1.1-2' }}</strong></td>@for (n of q.notes; track $index) { <td class="text-center">{{ n }}</td> }</tr>
            }
          </tbody>
        </table>
      </div>
      @if (cours.commentaires?.length) {
        <p class="mb-1"><strong>Commentaires</strong></p>
        @for (c of cours.commentaires; track c.id) {
          <div class="d-flex align-items-start gap-2 border-top py-2"><span style="white-space: pre-line">{{ c.texte }}</span>
            @if (moderation) { <button type="button" class="btn-pill btn-pill--contour ms-auto" (click)="retirer.emit(c.id)">Retirer</button> }</div>
        }
      }
    }
  `,
  styleUrls: ['../universite.scss'],
})
export class ResultatCoursComponent {
  @Input({ required: true }) cours!: ResultatCoursDto;
  @Input() moderation = false;
  @Output() readonly retirer = new EventEmitter<string>();
  readonly reponses = REPONSES;
}
