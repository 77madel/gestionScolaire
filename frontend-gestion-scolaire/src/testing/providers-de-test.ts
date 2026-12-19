import { importProvidersFrom, EnvironmentProviders, Provider } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { FeatherModule } from 'angular-feather';
import { allIcons } from 'angular-feather/icons';
import { TranslateModule } from '@ngx-translate/core';

/**
 * Fournisseurs communs aux tests unitaires (TestBed) : reprend ce que app.config.ts fournit à
 * l'application réelle (routeur, HttpClient, icônes Feather, traductions, animations), avec un HttpClient
 * de test qui n'envoie aucune requête réseau. À placer en tête du tableau `providers` d'un test :
 * un fournisseur déclaré après (ex. un faux ActivatedRoute) le remplace.
 */
export const providersDeTest: (Provider | EnvironmentProviders)[] = [
  provideRouter([]),
  provideHttpClient(),
  provideHttpClientTesting(),
  provideNoopAnimations(),
  importProvidersFrom(FeatherModule.pick(allIcons)),
  // Sans chargeur : les clés s'affichent telles quelles, aucun fichier i18n n'est téléchargé.
  importProvidersFrom(TranslateModule.forRoot()),
];
