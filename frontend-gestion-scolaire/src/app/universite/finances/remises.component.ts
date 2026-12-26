import { DatePipe, DecimalPipe } from '@angular/common';
import { Component } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { LIBELLES_REMISE, RemiseDto, STATUTS_REMISE, StatutRemise } from './finances.model';
import { FinancesService } from './finances.service';

/** Bourses, exonérations, remises et prises en charge à valider par une autre personne (EF-FIN-08). */
@Component({
  selector: 'app-remises',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './remises.component.html',
  styleUrls: ['../universite.scss'],
})
export class RemisesComponent {
  remises: RemiseDto[] | null = null;
  statut: StatutRemise | '' = 'A_VALIDER';
  recherche = '';
  chargement = false;
  erreur = '';
  readonly types = LIBELLES_REMISE;
  readonly statuts = STATUTS_REMISE;
  readonly codesStatut = Object.keys(STATUTS_REMISE) as StatutRemise[];

  constructor(readonly finances: FinancesService, readonly scolarite: ScolariteService) {}

  charger(annee: AnneeDto): void {
    this.remises = null;
    this.erreur = '';
    this.chargement = true;
    this.finances.remises(annee.id).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (r) => (this.remises = r),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get affichees(): RemiseDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return (this.remises ?? []).filter((r) => (!this.statut || r.statut === this.statut) && `${r.nom} ${r.prenom} ${r.nom} ${r.matricule} ${r.organisme ?? ''}`.toLowerCase().includes(mot));
  }

  valider(r: RemiseDto): void {
    this.executer(
      confirmer(`Valider ${r.montant.toLocaleString('fr-FR')} FCFA pour ${r.prenom} ${r.nom} ?`, 'Valider', 'Le montant à payer par l’étudiant baisse aussitôt.').pipe(
        switchMap(() => this.finances.validerRemise(r.id))
      )
    );
  }

  retirer(r: RemiseDto, action: 'refuser' | 'annuler'): void {
    const verbe = action === 'refuser' ? 'Refuser' : 'Annuler';
    this.executer(demanderTexte(`Pourquoi ${verbe.toLowerCase()} cette aide ?`, verbe, 500).pipe(switchMap((motif) => this.finances.retirerRemise(r.id, action, motif))));
  }

  private executer(action: Observable<RemiseDto>): void {
    executer(action, (r) => (this.remises = (this.remises ?? []).map((x) => (x.id === r.id ? r : x))));
  }
}
