import { Injectable, NgZone } from '@angular/core';
import { Router } from '@angular/router';
import { Subscription, fromEvent, merge, of, timer } from 'rxjs';
import { switchMap } from 'rxjs/operators';
import { AuthService } from './auth.service';
import Swal from 'sweetalert2';

/** Déconnexion volontaire après ce délai sans activité souris/clavier - cf. demande utilisateur. */
const DELAI_INACTIVITE_MS = 3 * 60 * 1000;

const EVENEMENTS_ACTIVITE = ['mousemove', 'mousedown', 'keydown', 'touchstart', 'scroll', 'wheel'];

/**
 * Déconnecte automatiquement l'utilisateur après 3 minutes sans activité souris/clavier, pour
 * protéger un poste resté ouvert sans surveillance - indépendant de la durée de vie du jeton JWT
 * (cf. jwt.expiration-ms/refresh-expiration-ms, rafraîchis silencieusement par ErrorInterceptor
 * tant que l'utilisateur est réellement actif). Ne surveille que pendant une session connectée :
 * aucun effet sur l'écran de connexion ni sur la vitrine publique.
 */
@Injectable({ providedIn: 'root' })
export class InactiviteService {
  private abonnementActivite: Subscription | null = null;

  constructor(private authService: AuthService, private router: Router, private zone: NgZone) {
    this.authService.session$.subscribe((session) => {
      if (session) {
        this.demarrerSurveillance();
      } else {
        this.arreterSurveillance();
      }
    });
  }

  private demarrerSurveillance(): void {
    this.arreterSurveillance();
    // Écoute des événements DOM en dehors de la zone Angular : évite un cycle de détection de
    // changements à chaque mouvement de souris, ce qui serait coûteux sur toute la durée de la session.
    this.zone.runOutsideAngular(() => {
      const activite$ = merge(...EVENEMENTS_ACTIVITE.map((evenement) => fromEvent(document, evenement)));
      this.abonnementActivite = merge(of(0), activite$)
        .pipe(switchMap(() => timer(DELAI_INACTIVITE_MS)))
        .subscribe(() => this.zone.run(() => this.deconnecterPourInactivite()));
    });
  }

  private arreterSurveillance(): void {
    this.abonnementActivite?.unsubscribe();
    this.abonnementActivite = null;
  }

  private deconnecterPourInactivite(): void {
    this.arreterSurveillance();
    if (!this.authService.estConnecte) return;
    this.authService.logout();
    Swal.fire({
      icon: 'info',
      title: 'Déconnecté pour inactivité',
      text: 'Vous avez été déconnecté après 3 minutes sans activité, pour protéger votre compte.',
    });
    this.router.navigate(['/authentication/signin']);
  }
}
