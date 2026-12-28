import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { Event, Router, NavigationStart, NavigationEnd, RouterModule } from '@angular/router';
import { PageLoaderComponent } from './layout/page-loader/page-loader.component';
import { HorsConnexionService } from './core/service/hors-connexion.service';
import { InactiviteService } from './core/service/inactivite.service';
@Component({
    selector: 'app-root',
    imports: [
        CommonModule,
        RouterModule,
        PageLoaderComponent,
    ],
    templateUrl: './app.component.html',
    styleUrls: ['./app.component.scss']
})
export class AppComponent {
  currentUrl!: string;
  // Injecté uniquement pour déclencher son constructeur dès le démarrage de l'app (singleton
  // root) : la surveillance d'inactivité doit démarrer avant toute interaction, pas à la demande.
  constructor(public _router: Router, private inactiviteService: InactiviteService, readonly horsConnexion: HorsConnexionService) {
    this._router.events.subscribe((routerEvent: Event) => {
      if (routerEvent instanceof NavigationStart) {
        this.currentUrl = routerEvent.url.substring(
          routerEvent.url.lastIndexOf('/') + 1
        );
      }
      if (routerEvent instanceof NavigationEnd) {
        /* empty */
      }
      window.scrollTo(0, 0);
    });
  }
}
