import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FeatherModule } from 'angular-feather';

/** Le serveur donne les grandes listes par pages de 50 (ENF-PER-04). */
export const LIGNES_PAR_PAGE = 50;

/** Passage d'une page à l'autre, sous une liste ; rien ne s'affiche quand tout tient sur une page. */
@Component({
  selector: 'app-pages',
  imports: [FeatherModule],
  template: `@if (pages > 1) {
    <div class="d-flex justify-content-center align-items-center gap-2 mt-3">
      <button type="button" class="btn-icone" title="Page précédente" aria-label="Page précédente" [disabled]="page === 0" (click)="aller.emit(page - 1)"><i-feather name="chevron-left" class="icon-16"></i-feather></button>
      <span>Page {{ page + 1 }} sur {{ pages }} <span class="text-muted">({{ total }} lignes)</span></span>
      <button type="button" class="btn-icone" title="Page suivante" aria-label="Page suivante" [disabled]="page + 1 >= pages" (click)="aller.emit(page + 1)"><i-feather name="chevron-right" class="icon-16"></i-feather></button>
    </div>
  }`,
  styleUrls: ['./universite.scss'],
})
export class PagesComponent {
  @Input() page = 0;
  @Input() total = 0;
  @Output() aller = new EventEmitter<number>();

  get pages(): number {
    return Math.max(1, Math.ceil(this.total / LIGNES_PAR_PAGE));
  }
}
