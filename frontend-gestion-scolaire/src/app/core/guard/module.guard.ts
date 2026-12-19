import { inject } from '@angular/core';
import { CanMatchFn, Route } from '@angular/router';
import { ProfilService } from '../service/profil.service';
import { Module } from '../models/api/profil.model';

/**
 * Une route qui déclare `data: { module: 'EXAMEN_BAC' }` n'existe pas pour un établissement dont
 * le profil n'active pas ce module : le routeur passe à la route suivante (au final la page 404),
 * comme le backend qui répond 404 sur les routes du module.
 */
export const moduleGuard: CanMatchFn = (route: Route) => {
  const module = route.data?.['module'] as Module | undefined;
  if (!module) {
    return true;
  }
  return inject(ProfilService).moduleActif$(module);
};
