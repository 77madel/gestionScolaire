import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { aujourdHui, decaler } from '../bornes-dates';
import { lundiDe } from './semaine';

/** Passe d'une semaine à l'autre, sans sortir des bornes données. */
@Component({
  selector: 'app-navigation-semaine',
  imports: [DatePipe, FeatherModule],
  template: `
    <div class="d-flex align-items-center gap-2">
      <button type="button" class="btn-icone" title="Semaine précédente" [disabled]="!!min && lundi <= min" (click)="aller(-7)">
        <i-feather name="chevron-left" class="icon-16"></i-feather></button>
      <strong class="text-nowrap">Du {{ lundi | date: 'dd/MM' }} au {{ dimanche | date: 'dd/MM/yyyy' }}</strong>
      <button type="button" class="btn-icone" title="Semaine suivante" [disabled]="!!max && dimanche >= max" (click)="aller(7)">
        <i-feather name="chevron-right" class="icon-16"></i-feather></button>
      @if (lundi !== courante && (!min || courante >= min) && (!max || courante <= max)) {
        <button type="button" class="btn-pill btn-pill--contour" (click)="lundiChange.emit(courante)">Cette semaine</button>
      }
    </div>
  `,
  styleUrls: ['../universite.scss'],
})
export class NavigationSemaineComponent {
  @Input({ required: true }) lundi = '';
  @Input() min = '';
  @Input() max = '';
  @Output() readonly lundiChange = new EventEmitter<string>();
  readonly courante = lundiDe(aujourdHui());

  get dimanche(): string {
    return decaler(this.lundi, { jours: 6 });
  }

  aller(jours: number): void {
    this.lundiChange.emit(decaler(this.lundi, { jours }));
  }
}
