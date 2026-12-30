import { DatePipe } from '@angular/common';
import { Component, Input, OnChanges } from '@angular/core';
import { EdtService, ModificationDto, aujourdhui, heure } from '@core';

/** Ce qui change dans les deux semaines : cours annulé, remplacé ou déplacé. Rien n'est montré quand tout est normal. */
@Component({
  selector: 'app-changements-cours',
  imports: [DatePipe],
  template: `
    @if (changements.length) {
      <div class="carte-arrondie mb-3">
        <h6>Changements à venir</h6>
        @for (m of changements; track m.id) {
          <div class="py-2 border-bottom">
            <strong>{{ m.date | date: 'dd/MM/yyyy' }}, {{ court(m.debut) }} : {{ m.matiere }}</strong> ({{ m.classe }})
            <span class="d-block">
              @if (m.type === 'REMPLACEMENT') { <span class="badge-statut badge-statut--vert">Remplacé</span> {{ m.remplacant }} remplace {{ m.enseignant }}. }
              @else if (m.type === 'DEPLACEMENT') { <span class="badge-statut badge-statut--bleu">Déplacé</span> Le {{ m.nouvelleDate | date: 'dd/MM/yyyy' }}, {{ court(m.nouveauDebut!) }} à {{ court(m.nouvelleFin!) }}, {{ m.nouvelleSalle }}. }
              @else { <span class="badge-statut badge-statut--orange">N'a pas lieu</span> {{ m.enseignant }} est absent(e). }
            </span>
          </div>
        }
      </div>
    }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class ChangementsCoursComponent implements OnChanges {
  @Input({ required: true }) qui!: 'classe' | 'enseignant';
  @Input({ required: true }) id = '';
  readonly court = heure;
  changements: ModificationDto[] = [];

  constructor(private service: EdtService) {}

  ngOnChanges(): void {
    const demande = this.id, jour = aujourdhui(), fin = new Date(`${jour}T12:00:00Z`);
    fin.setUTCDate(fin.getUTCDate() + 14);
    this.changements = [];
    // Sans réseau ou en cas d'erreur, l'emploi du temps habituel reste lisible.
    this.service.changementsDe(this.qui, demande, jour, fin.toISOString().slice(0, 10)).subscribe({ next: (c) => { if (demande === this.id) this.changements = c; }, error: () => undefined });
  }
}
