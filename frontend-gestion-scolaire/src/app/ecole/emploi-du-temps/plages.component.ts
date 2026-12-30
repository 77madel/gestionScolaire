import { Component, Input } from '@angular/core';
import { FORMULAIRE, JOURS, JourSemaine, PlageDto, jourEnLettres } from '@core';

/** Plages d'heures, jour par jour. La liste reçue est modifiée sur place. */
@Component({
  selector: 'app-plages',
  imports: [FORMULAIRE],
  template: `
    @for (j of jours; track j) {
      <div class="jour">
        <strong>{{ lettres(j) }}</strong>
        <div class="flex-grow-1">
          @for (p of duJour(j); track p) {
            <div class="d-flex flex-wrap align-items-center gap-2 mb-1">
              <input type="time" class="form-control champ-arrondi w-auto" [name]="nom('debut', p)" [attr.aria-label]="lettres(j) + ', de'" required [(ngModel)]="p.debut">
              <span>à</span>
              <input type="time" class="form-control champ-arrondi w-auto" [name]="nom('fin', p)" [attr.aria-label]="lettres(j) + ', à'" required [(ngModel)]="p.fin">
              <button type="button" class="btn-lien" (click)="retirer(p)">Retirer</button>
            </div>
          } @empty { <span class="text-muted small me-2">{{ vide }}</span> }
          <button type="button" class="btn-lien" (click)="ajouter(j)">Ajouter des heures</button>
        </div>
      </div>
    }
  `,
  styles: `
    .jour { display: flex; gap: 1rem; padding: 0.6rem 0; border-bottom: 1px solid var(--ui-border); }
    .jour > strong { width: 90px; flex-shrink: 0; }
    .btn-lien { border: 0; background: none; padding: 0; color: var(--ui-brand); font-size: 0.85rem; font-weight: 600; }
  `,
  styleUrls: ['../_ui-ecole.scss'],
})
export class PlagesComponent {
  @Input({ required: true }) plages: PlageDto[] = [];
  @Input() vide = 'Pas de cours';
  /** Ce qu'une nouvelle plage contient en plus des heures. */
  @Input() modele: object = {};
  readonly jours = JOURS;
  readonly lettres = jourEnLettres;
  private readonly numeros = new WeakMap<PlageDto, number>();
  private dernier = 0;

  duJour(jour: JourSemaine): PlageDto[] {
    return this.plages.filter((p) => p.jour === jour);
  }

  nom(quoi: string, p: PlageDto): string {
    if (!this.numeros.has(p)) this.numeros.set(p, ++this.dernier);
    return `${quoi}${this.numeros.get(p)}`;
  }

  ajouter(jour: JourSemaine): void {
    const matin = !this.duJour(jour).length;
    this.plages.push({ jour, debut: matin ? '08:00' : '15:00', fin: matin ? '12:00' : '17:00', ...this.modele });
  }

  retirer(p: PlageDto): void {
    this.plages.splice(this.plages.indexOf(p), 1);
  }
}
