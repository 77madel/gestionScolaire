import { Injectable } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';

@Injectable({
  providedIn: 'root',
})
export class LanguageService {
  /** Français en langue principale ; anglais disponible en option - cf. "Multilinguisme" (interface en français, extension possible). */
  public languages: string[] = ['fr', 'en'];

  constructor(public translate: TranslateService) {
    translate.addLangs(this.languages);

    // Le français est la langue de référence de l'application (cf. "Multilinguisme" : interface en
    // français, extension possible) : on ne se fie pas à la langue du navigateur pour choisir la
    // langue par défaut, seulement à un choix explicite déjà enregistré par l'utilisateur.
    const langEnregistree = localStorage.getItem('lang');
    translate.use(langEnregistree && this.languages.includes(langEnregistree) ? langEnregistree : 'fr');
  }

  public setLanguage(lang: string) {
    this.translate.use(lang);
    localStorage.setItem('lang', lang);
  }
}
