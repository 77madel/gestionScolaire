import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EMPTY, Observable, catchError, switchMap } from 'rxjs';
import { aujourdHui } from '../bornes-dates';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { CompteEtudiantComponent } from '../finances/compte-etudiant.component';
import { EquivalencesComponent } from '../programmes/equivalences.component';
import {
  InscriptionDto,
  LIBELLES_TYPE_INSCRIPTION,
  PREREQUIS,
  SITUATIONS,
  STATUTS_INSCRIPTION,
  UeSuivieDto,
} from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

/** Fiche d'inscription : frais, validation, UE suivies et groupes. */
@Component({
  selector: 'app-inscription-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, CompteEtudiantComponent, EquivalencesComponent],
  templateUrl: './inscription-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class InscriptionDetailComponent implements OnInit {
  inscription: InscriptionDto | null = null;
  erreur = '';
  derogation: { motif: string; echeance: string } | null = null;
  /** Null quand on ne la modifie pas. */
  nationalite: string | null = null;
  readonly jour = aujourdHui();
  readonly statuts = STATUTS_INSCRIPTION;
  readonly situations = SITUATIONS;
  readonly prerequis = PREREQUIS;
  readonly types = LIBELLES_TYPE_INSCRIPTION;

  private readonly destroyRef = inject(DestroyRef);

  constructor(readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    // D'une fiche à l'autre, Angular garde cet écran : un paiement ne doit pas aller à l'étudiant précédent.
    this.route.paramMap
      .pipe(
        switchMap((p) => {
          this.inscription = null;
          this.erreur = '';
          this.derogation = null;
          this.nationalite = null;
          return this.scolarite.inscription(p.get('id') as string).pipe(
            catchError((e: Error) => {
              this.erreur = e.message;
              return EMPTY;
            })
          );
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((i) => (this.inscription = i));
  }

  get modifiable(): boolean {
    return this.scolarite.peut('INSCRIPTIONS_GERER') && this.inscription?.statut !== 'ANNULEE';
  }

  get derogationValable(): boolean {
    return (this.inscription?.derogationEcheance ?? '') >= aujourdHui();
  }

  get peutValider(): boolean {
    const i = this.inscription;
    return !!i && (i.compte.verse >= i.minimum || this.derogationValable) && !this.prerequisBloque;
  }

  /** Il suit une UE dont un prérequis n'est pas acquis, et la formation l'interdit sans autorisation. */
  get prerequisBloque(): boolean {
    return this.uesInterdites.some((u) => u.suivie);
  }

  /** UE de son année qu'il ne peut pas suivre sans autorisation, options comprises. */
  get uesInterdites(): UeSuivieDto[] {
    const i = this.inscription;
    if (!i?.prerequisBloquants || i.prerequisMotif || i.statut === 'ANNULEE') return [];
    return i.semestres.flatMap((s) => s.ues).filter((u) => u.prerequis.some((p) => p.etat === 'NON_ACQUISE'));
  }

  autoriserSansPrerequis(i: InscriptionDto): void {
    this.executer(demanderTexte('Pourquoi autoriser ces UE sans leur prérequis ?', 'Autoriser', 500).pipe(switchMap((motif) => this.scolarite.autoriserSansPrerequis(i.id, motif))));
  }

  /** Les UE à suivre ont changé avec une équivalence. */
  recharger(i: InscriptionDto): void {
    this.executer(this.scolarite.inscription(i.id));
  }

  ouvrirDerogation(): void {
    this.derogation = { motif: '', echeance: '' };
  }

  enregistrerDerogation(i: InscriptionDto): void {
    if (this.derogation) this.executer(this.scolarite.accorderDerogation(i.id, this.derogation.motif, this.derogation.echeance));
  }

  enregistrerNationalite(i: InscriptionDto): void {
    executer(this.scolarite.changerNationalite(i.id, this.nationalite!), (modifiee) => {
      this.inscription = modifiee;
      this.nationalite = null;
    });
  }

  valider(i: InscriptionDto): void {
    this.executer(confirmer(`Valider l'inscription de ${i.prenom} ${i.nom} ?`, 'Valider').pipe(switchMap(() => this.scolarite.validerInscription(i.id))));
  }

  annuler(i: InscriptionDto): void {
    this.executer(
      demanderTexte("Pourquoi annuler cette inscription ?", "Annuler l'inscription", 500).pipe(
        switchMap((motif) => this.scolarite.annulerInscription(i.id, motif))
      )
    );
  }

  /** Une seule UE par groupe d'options : choisir l'une retire l'autre. */
  choisirOption(i: InscriptionDto, semestre: number, ue: UeSuivieDto): void {
    const options = i.semestres.flatMap((s) =>
      s.ues.filter((u) => !u.obligatoire && u.suivie && !(s.numero === semestre && u.groupeOption?.toLowerCase() === ue.groupeOption?.toLowerCase()))
    );
    this.executer(this.scolarite.choisirOptions(i.id, [...options, ue].map((u) => u.ueId)));
  }

  private executer(action: Observable<InscriptionDto>): void {
    executer(action, (i) => {
      this.inscription = i;
      this.derogation = null;
    });
  }
}
