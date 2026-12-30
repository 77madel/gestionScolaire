import { Component, Input } from '@angular/core';
import { ControlContainer, NgForm } from '@angular/forms';
import { DemandePreinscriptionDto, FORMULAIRE, LANGUES_FAMILLE } from '@core';

const DANS_LE_FORMULAIRE = [{ provide: ControlContainer, useExisting: NgForm }];

export function ficheVide(): DemandePreinscriptionDto {
  return {
    nom: '', prenom: '', dateNaissance: '', naissanceApproximative: false, lieuNaissance: null, sexe: '' as 'M', nationalite: 'Malienne', nomPere: null, nomMere: null, adresse: null,
    commune: null, niveauId: '', etablissementOrigine: null, tuteurNom: '', tuteurPrenom: '', tuteurLien: '', tuteurTelephone: '', tuteurWhatsapp: null, tuteurEmail: null,
    tuteurLangue: 'Français', accordDonnees: false, accordPhoto: false,
  };
}

/** Champs de l'enfant : les mêmes pour une famille sur la page publique et pour le secrétariat sans internet. */
@Component({
  selector: 'app-champs-enfant',
  imports: [FORMULAIRE],
  viewProviders: DANS_LE_FORMULAIRE,
  template: `
      <div class="row">
        <div class="col-md-6 mb-3"><label class="form-label" for="nom">Nom *</label><input id="nom" name="nom" class="form-control" [(ngModel)]="d.nom" required maxlength="100"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="prenom">Prénom *</label><input id="prenom" name="prenom" class="form-control" [(ngModel)]="d.prenom" required maxlength="100"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="sexe">Sexe *</label>
          <select id="sexe" name="sexe" class="form-select" [(ngModel)]="d.sexe" required><option value="" disabled>Choisir</option><option value="F">Féminin</option><option value="M">Masculin</option></select></div>
        @if (niveaux.length) {
        <div class="col-md-6 mb-3"><label class="form-label" for="niveau">Classe demandée *</label>
          <select id="niveau" name="niveau" class="form-select" [(ngModel)]="d.niveauId" required><option value="" disabled>Choisir</option>
            @for (n of niveaux; track n.id) { <option [value]="n.id">{{ n.libelle }}</option> }</select></div>
        }
        <div class="col-md-6 mb-3">
          @if (d.naissanceApproximative) {
            <label class="form-label" for="annee">Né(e) vers *</label>
            <input id="annee" name="annee" type="number" step="1" class="form-control" [ngModel]="annee" (ngModelChange)="d.dateNaissance = $event ? $event + '-01-01' : ''" required [min]="anneeEnCours - 40" [max]="anneeEnCours" placeholder="Ex. 2013">
          } @else {
            <label class="form-label" for="naissance">Date de naissance *</label>
            <input id="naissance" name="naissance" type="date" class="form-control" [(ngModel)]="d.dateNaissance" required [max]="aujourdHui">
          }
          <div class="form-check mt-2"><input id="approximative" name="approximative" type="checkbox" class="form-check-input" [(ngModel)]="d.naissanceApproximative" (ngModelChange)="d.dateNaissance = ''">
            <label class="form-check-label" for="approximative">Je connais seulement l'année</label></div>
        </div>
        <div class="col-md-6 mb-3"><label class="form-label" for="lieu">Lieu de naissance</label><input id="lieu" name="lieu" class="form-control" [(ngModel)]="d.lieuNaissance" maxlength="100"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="pere">Prénom et nom du père</label><input id="pere" name="pere" class="form-control" [(ngModel)]="d.nomPere" maxlength="200"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="mere">Prénom et nom de la mère</label><input id="mere" name="mere" class="form-control" [(ngModel)]="d.nomMere" maxlength="200"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="nationalite">Nationalité</label><input id="nationalite" name="nationalite" class="form-control" [(ngModel)]="d.nationalite" maxlength="60"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="origine">École de l'année dernière, si elle est différente</label><input id="origine" name="origine" class="form-control" [(ngModel)]="d.etablissementOrigine" maxlength="150"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="adresse">Quartier, adresse</label><input id="adresse" name="adresse" class="form-control" [(ngModel)]="d.adresse" maxlength="255"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="commune">Commune</label><input id="commune" name="commune" class="form-control" [(ngModel)]="d.commune" maxlength="100"></div>
      </div>`,
})
export class ChampsEnfantComponent {
  @Input({ required: true }) d!: DemandePreinscriptionDto;
  /** Vide : la classe se choisit ailleurs. */
  @Input() niveaux: { id: string; libelle: string }[] = [];
  readonly aujourdHui = new Date().toISOString().slice(0, 10);
  readonly anneeEnCours = new Date().getFullYear();

  get annee(): number | null {
    return this.d.dateNaissance ? +this.d.dateNaissance.slice(0, 4) : null;
  }
}

@Component({
  selector: 'app-champs-responsable',
  imports: [FORMULAIRE],
  viewProviders: DANS_LE_FORMULAIRE,
  template: `
      <div class="row">
        <div class="col-md-6 mb-3"><label class="form-label" for="t-nom">Nom *</label><input id="t-nom" name="tNom" class="form-control" [(ngModel)]="d.tuteurNom" required maxlength="100" autocomplete="family-name"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="t-prenom">Prénom *</label><input id="t-prenom" name="tPrenom" class="form-control" [(ngModel)]="d.tuteurPrenom" required maxlength="100" autocomplete="given-name"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="t-lien">Lien avec l'enfant *</label>
          <select id="t-lien" name="tLien" class="form-select" [(ngModel)]="d.tuteurLien" required><option value="" disabled>Choisir</option>@for (l of liens; track l) { <option [value]="l">{{ l }}</option> }</select></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="t-tel">Téléphone *</label>
          <input id="t-tel" name="tTel" type="tel" class="form-control" [(ngModel)]="d.tuteurTelephone" required minlength="8" maxlength="20" autocomplete="tel"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="t-wa">WhatsApp, s'il est différent</label><input id="t-wa" name="tWa" type="tel" class="form-control" [(ngModel)]="d.tuteurWhatsapp" maxlength="20"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="t-mail">E-mail</label><input id="t-mail" name="tMail" type="email" email class="form-control" [(ngModel)]="d.tuteurEmail" maxlength="150" autocomplete="email"></div>
        <div class="col-md-6 mb-3"><label class="form-label" for="t-langue">Langue *</label>
          <select id="t-langue" name="tLangue" class="form-select" [(ngModel)]="d.tuteurLangue" required>@for (l of langues; track l) { <option [value]="l">{{ l }}</option> }</select></div>
      </div>`,
})
export class ChampsResponsableComponent {
  @Input({ required: true }) d!: DemandePreinscriptionDto;
  readonly langues = LANGUES_FAMILLE;
  readonly liens = ['Père', 'Mère', 'Oncle', 'Tante', 'Grand-père', 'Grand-mère', 'Frère', 'Sœur', 'Tuteur légal'];
}
