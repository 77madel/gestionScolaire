import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { CanalReleve, ETATS_RAPPROCHEMENT, EtatRapprochement, ImportMobileDto, PaiementMobileDto, RapprochementDto } from './finances.model';
import { FinancesService } from './finances.service';
import { SiDroitDirective } from '../droits/si-droit.directive';

/** Compare le relevé de l'opérateur mobile, ou celui de la banque, aux reçus de l'université (EF-FIN-10). */
@Component({
  selector: 'app-paiements-mobiles',
  imports: [SiDroitDirective, DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './mobiles.component.html',
  styleUrls: ['../universite.scss'],
})
export class MobilesComponent implements OnInit {
  donnees: RapprochementDto | null = null;
  rapport: ImportMobileDto | null = null;
  etat: EtatRapprochement | '' = '';
  canal: CanalReleve = 'MOBILE';
  envoi = false;
  erreur = '';
  readonly etats = ETATS_RAPPROCHEMENT;
  readonly codesEtat = Object.keys(ETATS_RAPPROCHEMENT) as EtatRapprochement[];

  constructor(readonly finances: FinancesService) {}

  ngOnInit(): void {
    this.finances.rapprochement(this.canal).subscribe({ next: (d) => (this.donnees = d), error: (e: Error) => (this.erreur = e.message) });
  }

  changerCanal(canal: CanalReleve): void {
    this.canal = canal;
    this.donnees = null;
    this.rapport = null;
    this.etat = '';
    this.ngOnInit();
  }

  get lignes(): PaiementMobileDto[] {
    return (this.donnees?.lignes ?? []).filter((l) => !this.etat || l.etat === this.etat);
  }

  nombre(etat: EtatRapprochement): number {
    return (this.donnees?.lignes ?? []).filter((l) => l.etat === etat).length;
  }

  /** Lignes dont le relevé porte le matricule d'un étudiant connu. */
  get reconnues(): PaiementMobileDto[] {
    return (this.donnees?.lignes ?? []).filter((l) => l.etat === 'A_ATTRIBUER' && l.etudiant);
  }

  importer(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (!fichier) return;
    this.rapport = null;
    this.envoi = true;
    executer(
      this.finances.importerReleve(this.canal, fichier).pipe(
        switchMap((rapport) => {
          this.rapport = rapport;
          return this.finances.rapprochement(this.canal);
        }),
        finalize(() => (this.envoi = false))
      ),
      (d) => (this.donnees = d)
    );
  }

  attribuer(l: PaiementMobileDto): void {
    const montant = `${l.montant.toLocaleString('fr-FR')} FCFA`;
    this.executer(
      l.etudiant && l.matricule
        ? confirmer(`Encaisser ${montant} pour ${l.etudiant} ?`, 'Encaisser').pipe(switchMap(() => this.finances.attribuer(l.id, l.matricule as string)))
        : demanderTexte(`Matricule de l'étudiant qui a payé ${montant}`, 'Encaisser', 20).pipe(switchMap((matricule) => this.finances.attribuer(l.id, matricule)))
    );
  }

  attribuerReconnus(): void {
    this.executer(
      confirmer(`Encaisser les ${this.reconnues.length} paiement(s) reconnus ?`, 'Encaisser', 'Un reçu est créé pour chacun, au compte du matricule indiqué.').pipe(
        switchMap(() => this.finances.attribuerReconnus(this.canal))
      )
    );
  }

  ecarter(l: PaiementMobileDto): void {
    this.executer(
      demanderTexte(`Pourquoi écarter ${l.reference} ?`, 'Écarter', 500, "Ex. ce n'est pas un paiement d'étudiant").pipe(switchMap((motif) => this.finances.ecarter(l.id, motif)))
    );
  }

  reprendre(l: PaiementMobileDto): void {
    this.executer(this.finances.reprendre(l.id));
  }

  private executer(action: Observable<RapprochementDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (d) => (this.donnees = d));
  }
}
