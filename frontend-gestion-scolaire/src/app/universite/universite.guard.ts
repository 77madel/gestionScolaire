import { inject } from '@angular/core';
import { CanMatchFn } from '@angular/router';
import { Observable, isObservable, map, of, switchMap } from 'rxjs';
import { AuthService, moduleGuard, Role } from '@core';
import { DroitsService } from './droits/droits.service';

/**
 * Ouvre l'espace université aux seuls établissements de profil « Université ». Sans session, la
 * route est ignorée sans appeler le serveur : c'est AuthGuard qui renvoie vers la connexion. Les droits du
 * compte sont lus avant d'ouvrir l'écran, qui montre ses boutons selon eux.
 */
export const universiteGuard: CanMatchFn = (route, segments) => {
  if (!inject(AuthService).sessionValue) return false;
  const droits = inject(DroitsService);
  // Le module est imposé ici : une route qui oublierait de le déclarer s'ouvrirait aussi aux écoles.
  const actif = moduleGuard({ ...route, data: { ...route.data, module: 'LMD' } }, segments) as boolean | Observable<boolean>;
  return (isObservable(actif) ? actif : of(actif)).pipe(switchMap((ouvert) => (ouvert ? droits.charger().pipe(map(() => true)) : of(false))));
};

/** Le garant trouve son propre écran là où l'école accueille ses parents. */
export const garantGuard: CanMatchFn = () => inject(AuthService).sessionValue?.role === Role.PARENT;

/** Le bibliothécaire n'a que les écrans de la bibliothèque ; les autres comptes passent à la route suivante. */
export const bibliothecaireGuard: CanMatchFn = () => inject(AuthService).sessionValue?.role === Role.BIBLIOTHECAIRE;
