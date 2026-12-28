import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { ScolariteService } from '../scolarite.service';
import { FormulaireJustificatifComponent } from './formulaire-justificatif.component';
import { JustificatifDto, JustificatifSaisie, STATUTS_JUSTIFICATIF } from './presences.model';
import { PresencesService } from './presences.service';

/** La scolarité accepte ou refuse les justificatifs d'absence (EF-PRE-05). */
@Component({
  selector: 'app-justificatifs',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, FormulaireJustificatifComponent],
  templateUrl: './justificatifs.component.html',
  styleUrls: ['../universite.scss'],
})
export class JustificatifsComponent implements OnInit {
  justificatifs: JustificatifDto[] | null = null;
  recherche = '';
  tous = false;
  formulaire = false;
  enregistrement = false;
  erreur = '';
  readonly statuts = STATUTS_JUSTIFICATIF;

  constructor(readonly service: PresencesService, readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.charger();
  }

  get lignes(): JustificatifDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.justificatifs ?? []).filter((j) => (this.tous || j.statut === 'DEPOSE') && `${j.nom} ${j.prenom} ${j.nom} ${j.matricule}`.toLowerCase().includes(mot));
  }

  enregistrer(saisie: JustificatifSaisie): void {
    this.enregistrement = true;
    executer(this.service.deposer(saisie).pipe(finalize(() => (this.enregistrement = false))), () => {
      this.formulaire = false;
      this.charger();
    });
  }

  /** Revenir sur une décision demande toujours un motif. */
  accepter(j: JustificatifDto): void {
    this.decider(j.statut === 'DEPOSE'
      ? confirmer('Accepter ce justificatif ?', 'Accepter', `Toutes les absences de ${j.prenom} ${j.nom} entre ces dates deviennent justifiées.`).pipe(switchMap(() => this.service.decider(j.id, true, null)))
      : demanderTexte('Pourquoi accepter finalement ce justificatif ?', 'Accepter', 500).pipe(switchMap((motif) => this.service.decider(j.id, true, motif))));
  }

  refuser(j: JustificatifDto): void {
    this.decider(demanderTexte('Pourquoi refuser ce justificatif ? L’étudiant lira ce motif.', 'Refuser', 500, 'Ex. document illisible').pipe(
      switchMap((motif) => this.service.decider(j.id, false, motif))));
  }

  private decider(action: Observable<JustificatifDto>): void {
    executer(action, () => this.charger());
  }

  private charger(): void {
    this.service.justificatifs().subscribe({ next: (j) => (this.justificatifs = j), error: (e: Error) => (this.erreur = e.message) });
  }
}
