import { Injectable } from '@angular/core';
import {
  HttpRequest,
  HttpHandler,
  HttpEvent,
  HttpInterceptor,
  HttpErrorResponse,
} from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, from, of, throwError } from 'rxjs';
import { catchError, finalize, map, shareReplay, switchMap } from 'rxjs/operators';
import { AuthService } from '../service/auth.service';
import { estCoupure } from '../utils/coupure.util';
import { environment } from '../../../environments/environment';
import Swal from 'sweetalert2';

/**
 * Sur une 401 venant de l'API (jeton d'accès expiré, durée de vie 15 min côté backend),
 * tente un rafraîchissement automatique via /api/auth/refresh puis rejoue la requête
 * d'origine. Si le rafraîchissement échoue aussi (refresh token expiré/révoqué/absent),
 * déconnecte et renvoie vers l'écran de connexion - dans tous les cas la requête
 * appelante reçoit une réponse (succès ou erreur), jamais un blocage silencieux.
 */
@Injectable()
export class ErrorInterceptor implements HttpInterceptor {
  /** Partagé entre toutes les requêtes en 401 simultanées : un seul appel /refresh réel. */
  private rafraichissement$: Observable<string> | null = null;

  constructor(private authService: AuthService, private router: Router) {}

  intercept(request: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    return next.handle(request).pipe(
      catchError((erreur: HttpErrorResponse) => {
        const estRequeteApi = request.url.startsWith(environment.apiUrl);
        const estRouteAuth = request.url.includes('/auth/login') || request.url.includes('/auth/refresh');

        if (erreur.status === 401 && estRequeteApi && !estRouteAuth) {
          return this.rafraichirPuisRejouer(request, next, erreur);
        }

        // Compte créé avec un mot de passe généré automatiquement, pas encore changé - cf.
        // JwtAuthenticationFilter.routeAutoriseeAvantChangementMotDePasse (backend). Redirige vers
        // Mon Compte plutôt que de laisser l'utilisateur face à une 403 sans explication.
        if (erreur.status === 403 && erreur.error?.erreur === 'Changement de mot de passe requis') {
          this.router.navigate(['/mon-compte']);
        }

        return this.enClair(erreur);
      })
    );
  }

  /** Le message du serveur, y compris quand la réponse attendue était un fichier ; jamais un texte technique. */
  private enClair(erreur: HttpErrorResponse): Observable<never> {
    const message$ = erreur.error instanceof Blob
      ? from(erreur.error.text().then((texte) => JSON.parse(texte).message as string)).pipe(catchError(() => of('')))
      : of<string>(erreur.error?.message);
    return message$.pipe(switchMap((message) => throwError(() => new Error(
      message || (estCoupure(erreur) ? 'Le serveur ne répond pas. Vérifiez votre connexion.' : 'Une erreur est survenue. Réessayez dans un instant.'),
      // La réponse d'origine reste accessible : une coupure de réseau ne se traite pas comme un refus.
      { cause: erreur },
    ))));
  }

  private rafraichirPuisRejouer(
    request: HttpRequest<any>,
    next: HttpHandler,
    erreurOrigine: HttpErrorResponse
  ): Observable<HttpEvent<any>> {
    if (!this.rafraichissement$) {
      this.rafraichissement$ = this.authService.refresh().pipe(
        map((reponse) => reponse.token),
        catchError((erreurRefresh) => {
          // Pas de connexion : la session reste ouverte, elle sera renouvelée au retour du réseau.
          if (estCoupure(erreurRefresh)) return throwError(() => erreurRefresh);
          this.authService.logout();
          // Sans ce message, l'utilisateur se retrouvait renvoyé sur l'écran de connexion sans
          // aucune explication ("session expirée sans prévenir") - cf. signalement utilisateur.
          // Le message du backend ("Session remplacée", ex. connexion sur un autre appareil) est
          // repris s'il existe, sinon un message générique de fin de session.
          Swal.fire({
            icon: 'info',
            title: 'Session terminée',
            text: erreurOrigine.error?.message || 'Votre session a expiré. Veuillez vous reconnecter.',
          });
          this.router.navigate(['/authentication/signin']);
          return throwError(() => erreurRefresh);
        }),
        // Un seul appel HTTP réel, son résultat (succès ou échec) est partagé par
        // toutes les requêtes qui attendaient ; le cycle suivant repart à zéro.
        shareReplay(1),
        finalize(() => (this.rafraichissement$ = null))
      );
    }

    return this.rafraichissement$.pipe(
      switchMap((token) => next.handle(this.cloneAvecToken(request, token)).pipe(catchError((erreur: HttpErrorResponse) => this.enClair(erreur))))
    );
  }

  private cloneAvecToken(request: HttpRequest<any>, token: string): HttpRequest<any> {
    return request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }
}
