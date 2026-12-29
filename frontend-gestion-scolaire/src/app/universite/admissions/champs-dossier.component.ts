import { Component, Input } from '@angular/core';
import { ControlContainer, NgForm } from '@angular/forms';
import { FORMULAIRE } from '../formulaire';
import { bornesNaissance } from '../bornes-dates';
import { CandidatureSaisieDto, LIBELLES_LIEN_GARANT, LienGarant } from '../scolarite.model';

/** Champs d'un dossier de candidature, communs à l'agent et au candidat en ligne ; à placer dans un formulaire. */
@Component({
  selector: 'app-champs-dossier',
  imports: [FORMULAIRE],
  templateUrl: './champs-dossier.component.html',
  viewProviders: [{ provide: ControlContainer, useExisting: NgForm }],
})
export class ChampsDossierComponent {
  @Input({ required: true }) dossier!: CandidatureSaisieDto;
  /** Réservé à l'agent : rattacher le dossier à un ancien étudiant. */
  @Input() avecMatricule = false;
  readonly liens = LIBELLES_LIEN_GARANT;
  readonly codesLien = Object.keys(LIBELLES_LIEN_GARANT) as LienGarant[];
  readonly naissance = bornesNaissance();
  readonly anneeCourante = new Date().getFullYear();
}
