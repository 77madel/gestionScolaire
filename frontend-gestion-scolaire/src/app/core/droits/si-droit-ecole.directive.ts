import { Directive, Input, TemplateRef, ViewContainerRef, effect, signal } from '@angular/core';
import { Exigence } from './droits-ecole.model';
import { DroitsEcoleService } from './droits-ecole.service';

/** Affiche un élément seulement si le compte connecté a ce droit dans son école : *siDroitEcole="'INSCRIRE'". */
@Directive({ selector: '[siDroitEcole]' })
export class SiDroitEcoleDirective {
  private readonly exigence = signal<Exigence | null>(null);
  private affiche = false;

  constructor(modele: TemplateRef<unknown>, vue: ViewContainerRef, droits: DroitsEcoleService) {
    droits.charger().subscribe();
    effect(() => {
      const exigence = this.exigence();
      const visible = !!exigence && droits.peut(exigence);
      if (visible === this.affiche) return;
      this.affiche = visible;
      if (visible) vue.createEmbeddedView(modele);
      else vue.clear();
    });
  }

  @Input() set siDroitEcole(exigence: Exigence) {
    this.exigence.set(exigence);
  }
}
