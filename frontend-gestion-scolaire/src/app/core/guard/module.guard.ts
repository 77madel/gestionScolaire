import { inject } from '@angular/core';
import { CanMatchFn, Route } from '@angular/router';
import { map } from 'rxjs';
import { ProfilService } from '../service/profil.service';
import { Module } from '../models/api/profil.model';

/**
 * Une route qui déclare `data: { module: 'EXAMEN_BAC' }` (ou `modules: [...]`, l'un d'eux suffisant) n'existe pas pour un établissement dont
 * le profil n'active pas ce module : le routeur passe à la route suivante (au final la page 404),
 * comme le backend qui répond 404 sur les routes du module.
 */
export const moduleGuard: CanMatchFn = (route: Route) => {
  const modules = modulesDeLaRoute(route.data);
  if (modules.length === 0) {
    return true;
  }
  const profilService = inject(ProfilService);
  return profilService.charger().pipe(map(() => modules.some((m) => profilService.moduleActif(m))));
};

/** `data.module` (un module) ou `data.modules` (l'un d'eux suffit, ex. DEF ou BAC). */
export function modulesDeLaRoute(data: Record<string, unknown> | undefined): Module[] {
  const un = data?.['module'] as Module | undefined;
  const plusieurs = (data?.['modules'] as Module[] | undefined) ?? [];
  return un ? [un, ...plusieurs] : plusieurs;
}
