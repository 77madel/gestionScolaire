import { Directive, Input, TemplateRef, ViewContainerRef, effect, signal } from '@angular/core';
import { Droit } from './droits.model';
import { DroitsService } from './droits.service';

/** Affiche un élément seulement si le compte connecté a ce droit : *siDroit="'STAGES_GERER'". */
@Directive({ selector: '[siDroit]' })
export class SiDroitDirective {
  private readonly droit = signal<Droit | null>(null);
  private affiche = false;

  constructor(modele: TemplateRef<unknown>, vue: ViewContainerRef, droits: DroitsService) {
    effect(() => {
      const droit = this.droit();
      const visible = !!droit && droits.peut(droit);
      if (visible === this.affiche) return;
      this.affiche = visible;
      if (visible) vue.createEmbeddedView(modele);
      else vue.clear();
    });
  }

  @Input() set siDroit(droit: Droit) {
    this.droit.set(droit);
  }
}
