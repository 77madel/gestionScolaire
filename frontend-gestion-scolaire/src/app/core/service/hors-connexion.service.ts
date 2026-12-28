import { Injectable, inject, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { SwUpdate } from '@angular/service-worker';
import { filter, take } from 'rxjs';

/** L'application reste sur l'appareil : dit si le réseau manque, et prend la nouvelle version dès qu'elle est prête. */
@Injectable({ providedIn: 'root' })
export class HorsConnexionService {
  readonly coupe = signal(!navigator.onLine);

  constructor(router: Router) {
    window.addEventListener('online', () => this.coupe.set(false));
    window.addEventListener('offline', () => this.coupe.set(true));

    const versions = inject(SwUpdate, { optional: true });
    if (!versions?.isEnabled) return;
    // À la première visite, les écrans déjà chargés ne sont pas passés par la copie : on les y met.
    if (!navigator.serviceWorker.controller) {
      navigator.serviceWorker.addEventListener('controllerchange', () =>
        performance.getEntriesByType('resource').filter((r) => r.name.startsWith(window.location.origin) && r.name.endsWith('.js'))
          .forEach((r) => fetch(r.name).catch(() => undefined)), { once: true });
    }
    // Au changement de page seulement : une saisie en cours n'est pas perdue.
    versions.versionUpdates.pipe(filter((e) => e.type === 'VERSION_READY'), take(1)).subscribe(() =>
      router.events.pipe(filter((e) => e instanceof NavigationEnd), take(1)).subscribe(() => this.recharger()));
    versions.unrecoverable.subscribe(() => this.recharger());
  }

  private recharger(): void {
    if (navigator.onLine) window.location.reload();
  }
}
