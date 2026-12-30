import { Injectable, NgZone } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, Subscription, fromEvent, merge, of, timer } from 'rxjs';
import { switchMap, tap } from 'rxjs/operators';
import { AuthService } from './auth.service';
import { ProfilService } from './profil.service';
import Swal from 'sweetalert2';

/** Délai utilisé tant que le réglage de l'établissement n'est pas connu (valeur historique). */
export const DELAI_INACTIVITE_DEFAUT_MINUTES = 15;

/** L'avertissement « Vous allez être déconnecté » s'affiche ce temps avant la déconnexion. */
export const AVERTISSEMENT_AVANT_MS = 2 * 60 * 1000;

const EVENEMENTS_ACTIVITE = ['mousemove', 'mousedown', 'keydown', 'touchstart', 'scroll', 'wheel'];

/**
 * Déconnecte automatiquement l'utilisateur après le délai d'inactivité réglé par l'établissement
 * (15 minutes par défaut, 15 à 30 conseillées), avec un avertissement 2 minutes avant, pour protéger un
 * poste resté ouvert sans surveillance. Indépendant de la durée de vie du jeton JWT (rafraîchi
 * silencieusement par ErrorInterceptor tant que l'utilisateur est actif). Ne surveille que pendant
 * une session connectée : aucun effet sur l'écran de connexion ni sur la vitrine publique.
 */
@Injectable({ providedIn: 'root' })
export class InactiviteService {
  private abonnementActivite: Subscription | null = null;
  private avertissementAffiche = false;

  constructor(
    private authService: AuthService,
    private router: Router,
    private zone: NgZone,
    private profilService: ProfilService
  ) {
    this.authService.session$.subscribe((session) => {
      if (session) {
        this.demarrerSurveillance();
        // Le réglage de l'établissement remplace le délai par défaut dès qu'il est connu.
        this.profilService.charger().subscribe(() => {
          if (this.authService.estConnecte) this.demarrerSurveillance();
        });
      } else {
        this.arreterSurveillance();
      }
    });
  }

  /** Délai effectif en millisecondes. */
  get delaiMs(): number {
    const minutes = this.profilService.profil()?.delaiInactiviteMinutes ?? DELAI_INACTIVITE_DEFAUT_MINUTES;
    return Math.max(1, minutes) * 60 * 1000;
  }

  private demarrerSurveillance(): void {
    this.arreterSurveillance();
    // Écoute des événements DOM en dehors de la zone Angular : évite un cycle de détection de
    // changements à chaque mouvement de souris, ce qui serait coûteux sur toute la durée de la session.
    this.zone.runOutsideAngular(() => {
      const activite$ = merge(...EVENEMENTS_ACTIVITE.map((evenement) => fromEvent(document, evenement)));
      this.abonnementActivite = merge(of(0), activite$)
        .pipe(
          tap(() => this.fermerAvertissement()),
          switchMap(() => this.compteARebours(this.delaiMs))
        )
        .subscribe(() => this.zone.run(() => this.deconnecterPourInactivite()));
    });
  }

  /** Attend le délai, en affichant l'avertissement 2 min avant la fin (si le délai le permet). */
  private compteARebours(delaiMs: number): Observable<number> {
    if (delaiMs <= AVERTISSEMENT_AVANT_MS) {
      return timer(delaiMs);
    }
    return timer(delaiMs - AVERTISSEMENT_AVANT_MS).pipe(
      tap(() => this.zone.run(() => this.avertir())),
      switchMap(() => timer(AVERTISSEMENT_AVANT_MS))
    );
  }

  private avertir(): void {
    if (!navigator.onLine) return;
    this.avertissementAffiche = true;
    Swal.fire({
      icon: 'warning',
      title: 'Vous allez être déconnecté',
      text: 'Sans activité de votre part, vous serez déconnecté dans 2 minutes. Bougez la souris ou appuyez sur une touche pour rester connecté.',
      timer: AVERTISSEMENT_AVANT_MS,
      timerProgressBar: true,
      showConfirmButton: true,
      confirmButtonText: 'Rester connecté',
    });
  }

  private fermerAvertissement(): void {
    if (this.avertissementAffiche) {
      this.avertissementAffiche = false;
      this.zone.run(() => Swal.close());
    }
  }

  private arreterSurveillance(): void {
    this.abonnementActivite?.unsubscribe();
    this.abonnementActivite = null;
  }

  private deconnecterPourInactivite(): void {
    this.avertissementAffiche = false;
    // Sans réseau, il serait impossible de se reconnecter : l'appel de toute une journée serait bloqué.
    if (!navigator.onLine) return this.demarrerSurveillance();
    this.arreterSurveillance();
    if (!this.authService.estConnecte) return;
    const minutes = Math.round(this.delaiMs / 60000);
    this.authService.logout();
    Swal.fire({
      icon: 'info',
      title: 'Déconnecté pour inactivité',
      text: `Vous avez été déconnecté après ${minutes} minute${minutes > 1 ? 's' : ''} sans activité, pour protéger votre compte.`,
    });
    this.router.navigate(['/authentication/signin']);
  }
}
