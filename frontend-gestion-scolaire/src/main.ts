import { provideZoneChangeDetection } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { AppComponent } from 'app/app.component';
import { appConfig } from 'app/app.config';
import { protegerLesFenetres } from 'app/core/formulaire/fenetres';

protegerLesFenetres();

// Angular 21 ne surveille plus l'écran avec zone.js par défaut ; l'application en dépend encore.
bootstrapApplication(AppComponent, {
  ...appConfig,
  providers: [provideZoneChangeDetection(), ...appConfig.providers],
}).catch((err) => console.error(err));
