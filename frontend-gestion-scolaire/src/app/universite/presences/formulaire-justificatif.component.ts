import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FORMULAIRE } from '../formulaire';
import { aujourdHui, decaler } from '../bornes-dates';
import { JustificatifSaisie } from './presences.model';

const DUREE_MAX_JOURS = 90;

/** Dépôt d'un justificatif : par l'étudiant, avec un document, ou au guichet, avec un matricule. */
@Component({
  selector: 'app-formulaire-justificatif',
  imports: [FORMULAIRE],
  template: `
    <form #f="ngForm" class="row align-items-end" (ngSubmit)="soumettre()" [manque]="manque">
      @if (guichet) {
        <div class="col-md-3 mb-3"><label class="form-label" for="matricule">Matricule *</label>
          <input id="matricule" name="matricule" class="form-control" [(ngModel)]="saisie.matricule" required maxlength="20"></div>
      }
      <div class="col-md-3 col-6 mb-3"><label class="form-label" for="debut">Premier jour d'absence *</label>
        <input id="debut" name="debut" type="date" class="form-control" [min]="min" [max]="jour" [(ngModel)]="saisie.debut" required></div>
      <div class="col-md-3 col-6 mb-3"><label class="form-label" for="fin">Dernier jour (si plusieurs)</label>
        <input id="fin" name="fin" type="date" class="form-control" [min]="saisie.debut || min" [max]="finMax" [(ngModel)]="saisie.fin"></div>
      <div class="col-md-6 mb-3"><label class="form-label" for="motif">Raison *</label>
        <input id="motif" name="motif" class="form-control" [(ngModel)]="saisie.motif" required maxlength="500" placeholder="Ex. maladie, avec certificat médical"></div>
      <div class="col-md-6 mb-3"><label class="form-label" for="fichier">Document (PDF ou photo, 5 Mo au plus) {{ guichet ? '' : '*' }}</label>
        <input #champ id="fichier" type="file" class="form-control" accept="application/pdf,image/jpeg,image/png" (change)="saisie.fichier = champ.files?.[0] ?? null"></div>
      <div class="col-12"><button type="submit" class="btn btn-primary" [disabled]="occupe">{{ guichet ? 'Enregistrer' : 'Envoyer à la scolarité' }}</button></div>
    </form>
  `,
})
export class FormulaireJustificatifComponent {
  @Input() guichet = false;
  @Input() occupe = false;
  @Output() readonly envoyer = new EventEmitter<JustificatifSaisie>();
  saisie: JustificatifSaisie = { matricule: null, debut: '', fin: '', motif: '', fichier: null };
  readonly jour = aujourdHui();
  readonly min = decaler(aujourdHui(), { jours: -365 });

  get finMax(): string {
    return decaler(this.saisie.debut || this.jour, { jours: DUREE_MAX_JOURS });
  }

  get manque(): string {
    const { debut, fin, fichier } = this.saisie;
    if (debut && fin && fin < debut) return "Le dernier jour doit venir après le premier jour d'absence.";
    return this.guichet || fichier ? '' : 'Joins le document qui justifie ton absence.';
  }

  get valide(): boolean {
    const { debut, fin, motif, fichier } = this.saisie;
    return !!debut && debut >= this.min && debut <= this.jour && (!fin || (fin >= debut && fin <= this.finMax)) && !!motif.trim() && (this.guichet || !!fichier);
  }

  soumettre(): void {
    if (this.valide) this.envoyer.emit({ ...this.saisie, fin: this.saisie.fin || this.saisie.debut });
  }
}
