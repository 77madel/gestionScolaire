import { Directive, Input, OnDestroy, TemplateRef, ViewContainerRef } from '@angular/core';
import { Subscription } from 'rxjs';
import { ProfilService } from '../service/profil.service';
import { Module } from '../models/api/profil.model';

/**
 * Affiche son contenu seulement si le module est actif pour l'établissement :
 * `<li *siModule="'EXAMEN_BAC'">Examens du BAC</li>`.
 */
@Directive({ selector: '[siModule]', standalone: true })
export class SiModuleDirective implements OnDestroy {
  private abonnement?: Subscription;
  private affiche = false;

  constructor(
    private readonly template: TemplateRef<unknown>,
    private readonly vue: ViewContainerRef,
    private readonly profilService: ProfilService
  ) {}

  @Input() set siModule(module: Module) {
    this.abonnement?.unsubscribe();
    this.abonnement = this.profilService.moduleActif$(module).subscribe((actif) => this.basculer(actif));
  }

  private basculer(actif: boolean): void {
    if (actif && !this.affiche) {
      this.vue.createEmbeddedView(this.template);
    } else if (!actif && this.affiche) {
      this.vue.clear();
    }
    this.affiche = actif;
  }

  ngOnDestroy(): void {
    this.abonnement?.unsubscribe();
  }
}
