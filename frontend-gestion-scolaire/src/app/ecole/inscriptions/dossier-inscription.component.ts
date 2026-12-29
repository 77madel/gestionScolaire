import { DatePipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, OnDestroy, Output, SimpleChanges, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, filter, finalize, from, map, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import {
  AuthService, CarteEleveService, DossierInscriptionDto, EleveService, InscriptionService, ORIGINES_INSCRIPTION, PIECES, Role, StatutDossier, TYPES_INSCRIPTION, confirmer, demanderTexte,
  estAdmis, executer, naissance,
} from '@core';
import { DoublonsComponent } from '../partage/doublons.component';
import { StatutDossierComponent } from '../partage/statut-dossier.component';

const JOURS_PROVISOIRES = 90;

/** Un dossier : ce qu'il faut regarder, puis ce que chacun peut faire. La direction décide, le secrétariat complète (INS-15). */
@Component({
  selector: 'app-dossier-inscription',
  imports: [DatePipe, RouterLink, FeatherModule, DoublonsComponent, StatutDossierComponent],
  templateUrl: './dossier-inscription.component.html',
  styleUrls: ['../_ui-ecole.scss', './dossier-inscription.component.scss'],
})
export class DossierInscriptionComponent implements OnChanges, OnDestroy {
  @Input({ required: true }) dossier!: DossierInscriptionDto;
  /** Sur la fiche elle-même, le lien vers la fiche n'a pas de sens. */
  @Input() surLaFiche = false;
  @Output() change = new EventEmitter<void>();

  photoUrl: string | null = null;
  enCours = false;
  readonly pieces = PIECES;
  readonly types = TYPES_INSCRIPTION;
  readonly origines = ORIGINES_INSCRIPTION;
  readonly direction = inject(AuthService).sessionValue?.role === Role.ADMINISTRATEUR;
  private readonly service = inject(InscriptionService);
  private readonly eleves = inject(EleveService);
  private readonly cartes = inject(CarteEleveService);

  ngOnChanges(changements: SimpleChanges): void {
    const avant = changements['dossier']?.previousValue as DossierInscriptionDto | undefined;
    if (!this.dossier.photo || avant?.eleveId === this.dossier.eleveId) return;
    this.eleves.obtenirPhoto(this.dossier.eleveId).subscribe({ next: (b) => (this.photoUrl = URL.createObjectURL(b)), error: () => undefined });
  }

  ngOnDestroy(): void {
    if (this.photoUrl) URL.revokeObjectURL(this.photoUrl);
  }

  get nom(): string {
    return `${this.dossier.prenom} ${this.dossier.nom}`;
  }

  get ne(): string {
    return `né(e) ${this.dossier.naissanceApproximative ? '' : 'le '}${naissance(this.dossier)}`;
  }

  get pleine(): boolean {
    return !!this.dossier.capacite && this.dossier.effectif > this.dossier.capacite;
  }

  get manquantes(): string {
    return this.dossier.piecesManquantes.map((p) => PIECES[p].toLowerCase()).join(', ');
  }

  get aDecider(): boolean {
    return this.dossier.statut !== StatutDossier.VALIDE && this.dossier.statut !== StatutDossier.REJETE;
  }

  get admis(): boolean {
    return estAdmis(this.dossier.statut);
  }

  get aRenvoyer(): boolean {
    return this.dossier.statut === StatutDossier.INCOMPLET || this.dossier.statut === StatutDossier.A_CORRIGER;
  }

  get echu(): boolean {
    return !!this.dossier.provisoireJusquAu && this.dossier.provisoireJusquAu < new Date().toISOString().slice(0, 10);
  }

  valider(): void {
    const reserves = [
      this.manquantes && `il manque : ${this.manquantes}`,
      this.dossier.doublons.length && 'un élève déjà enregistré lui ressemble',
      this.pleine && `la classe ${this.dossier.classe} est pleine`,
      !this.dossier.responsableConnu && "aucun responsable n'est enregistré",
    ].filter(Boolean);
    this.faire(
      confirmer(`Valider l'inscription de ${this.nom} ?`, 'Valider', reserves.length ? `Attention : ${reserves.join(' ; ')}.` : 'La carte est générée, et le parent reçoit son compte.').pipe(
        switchMap(() => this.service.valider(this.dossier.id))
      ),
      (carte) =>
        Swal.fire({ icon: 'success', title: 'Inscription validée', text: 'La carte est prête.', showCancelButton: true, confirmButtonText: 'Télécharger la carte', cancelButtonText: 'Fermer' }).then(
          (r) => r.isConfirmed && this.cartes.telecharger(carte.id, `carte-${this.dossier.matricule}.pdf`)
        )
    );
  }

  accepterProvisoirement(): void {
    const jour = (dans: number) => new Date(Date.now() + dans * 86_400_000).toISOString().slice(0, 10);
    this.faire(
      from(
        Swal.fire({
          title: `Accueillir ${this.nom} provisoirement`,
          text: "L'élève suit les cours et reçoit une carte provisoire. Jusqu'à quand ?",
          input: 'date',
          inputValue: this.dossier.provisoireJusquAu && !this.echu ? this.dossier.provisoireJusquAu : jour(JOURS_PROVISOIRES),
          inputAttributes: { min: jour(1) },
          showCancelButton: true,
          confirmButtonText: 'Accueillir',
          cancelButtonText: 'Annuler',
          inputValidator: (v) => (!v || v <= jour(0) ? 'Choisissez une date à venir.' : null),
        })
      ).pipe(
        filter((r) => r.isConfirmed),
        map((r) => r.value as string),
        switchMap((date) => this.service.accepterProvisoirement(this.dossier.id, date, this.manquantes ? `En attente : ${this.manquantes}`.slice(0, 255) : ''))
      )
    );
  }

  corriger(): void {
    this.faire(demanderTexte('Que faut-il corriger ?', 'Renvoyer au secrétariat', 255, 'Ex. La photo est floue').pipe(switchMap((m) => this.service.demanderCorrection(this.dossier.id, m))));
  }

  refuser(): void {
    this.faire(demanderTexte(`Pourquoi refuser le dossier de ${this.nom} ?`, 'Refuser', 255).pipe(switchMap((m) => this.service.rejeter(this.dossier.id, m))));
  }

  marquerIncomplet(): void {
    this.faire(demanderTexte('Que manque-t-il ?', 'Marquer incomplet', 255, 'Ex. Extrait de naissance').pipe(switchMap((m) => this.service.marquerIncomplet(this.dossier.id, m))));
  }

  soumettre(): void {
    this.faire(this.service.soumettre(this.dossier.id));
  }

  rappeler(): void {
    this.faire(
      confirmer('Rappeler la famille ?', 'Envoyer', `Le contact principal reçoit un message : il manque ${this.manquantes}.`).pipe(switchMap(() => this.service.rappelerPieces(this.dossier.id))),
      () => Swal.fire({ icon: 'success', title: 'Rappel envoyé', timer: 1500, showConfirmButton: false })
    );
  }

  private faire<T>(action: Observable<T>, ensuite: (r: T) => void = () => undefined): void {
    this.enCours = true;
    executer(action.pipe(finalize(() => (this.enCours = false))), (r) => {
      ensuite(r);
      this.change.emit();
    });
  }
}
