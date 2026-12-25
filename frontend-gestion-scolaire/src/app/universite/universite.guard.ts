import { inject } from '@angular/core';
import { CanMatchFn } from '@angular/router';
import { AuthService, moduleGuard } from '@core';

/**
 * Ouvre l'espace université aux seuls établissements de profil « Université ». Sans session, la
 * route est ignorée sans appeler le serveur : c'est AuthGuard qui renvoie vers la connexion.
 */
export const universiteGuard: CanMatchFn = (route, segments) =>
  inject(AuthService).sessionValue ? moduleGuard(route, segments) : false;
