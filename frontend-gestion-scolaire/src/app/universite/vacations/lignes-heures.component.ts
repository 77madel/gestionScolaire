import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { groupesDe } from '../planning/planning.model';
import { ETAPES, HeureDto, dureeSeance } from './vacations.model';

/** Séances terminées et leur suivi ; une case par ligne quand on peut agir dessus. */
@Component({
  selector: 'app-lignes-heures',
  imports: [DatePipe, DecimalPipe],
  template: `
    <div class="table-responsive">
      <table class="table table-universite align-middle mb-0">
        <thead><tr>
          @if (choix) { <th><input type="checkbox" class="case-ligne" aria-label="Tout choisir" [checked]="heures.length > 0 && choix.size === heures.length" (change)="toutBasculer()"></th> }
          <th>Séance</th>@if (!mien) { <th>Enseignant</th> }<th>Cours</th><th>Durée</th><th>Appel et cahier</th><th>Suivi</th></tr></thead>
        <tbody>
          @for (h of heures; track h.seance.id) {
            <tr>
              @if (choix) { <td><input type="checkbox" class="case-ligne" aria-label="Choisir cette séance" [checked]="choix.has(h.seance.id)" (change)="basculer(h.seance.id)"></td> }
              <td class="text-nowrap">{{ h.seance.debut | date: 'EEE dd/MM/yyyy' }}<br><small class="text-muted">{{ h.seance.debut | date: 'HH:mm' }} à {{ h.seance.fin | date: 'HH:mm' }}</small></td>
              @if (!mien) { <td>{{ h.seance.enseignant }}</td> }
              <td>{{ h.seance.ecIntitule }}<br><small class="text-muted">{{ groupes(h.seance) }}</small></td>
              <td class="text-nowrap">{{ duree(h.seance) | number: '1.0-2' }} h</td>
              <td><small class="d-block" [class.text-danger]="!h.appel">{{ h.appel ? 'Appel fait' : 'Sans appel' }}</small>
                <small class="d-block" [class.text-danger]="!h.cahier">{{ h.cahier ? 'Cahier rempli' : 'Cahier vide' }}</small></td>
              <td><span [class]="etapes[h.etape].badge">{{ etapes[h.etape].libelle }}</span>
                @if (h.valideeLe) { <small class="d-block text-muted">Validée par {{ h.valideePar }} le {{ h.valideeLe | date: 'dd/MM' }}</small> }
                @if (h.approuveeLe) { <small class="d-block text-muted">Approuvée par {{ h.approuveePar }} le {{ h.approuveeLe | date: 'dd/MM' }}</small> }
                @if (h.etat) { <small class="d-block text-muted">État {{ h.etat }}</small> }</td>
            </tr>
          } @empty { <tr><td [attr.colspan]="7" class="text-center text-muted py-4">Aucune séance à cette étape.</td></tr> }
        </tbody>
      </table>
    </div>`,
  styleUrls: ['../universite.scss'],
})
export class LignesHeuresComponent {
  @Input({ required: true }) heures!: HeureDto[];
  /** Séances cochées ; absent quand il n'y a rien à faire. */
  @Input() choix: Set<string> | null = null;
  @Input() mien = false;
  @Output() readonly choisi = new EventEmitter<Set<string>>();
  readonly etapes = ETAPES;
  readonly groupes = groupesDe;
  readonly duree = dureeSeance;

  basculer(id: string): void {
    const choix = new Set(this.choix);
    if (!choix.delete(id)) choix.add(id);
    this.choisi.emit(choix);
  }

  toutBasculer(): void {
    this.choisi.emit(new Set(this.choix!.size === this.heures.length ? [] : this.heures.map((h) => h.seance.id)));
  }
}
