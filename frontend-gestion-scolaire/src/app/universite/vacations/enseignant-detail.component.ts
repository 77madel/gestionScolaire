import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { LignesServiceComponent } from './lignes-service.component';
import { ListeEtatsComponent } from './liste-etats.component';
import { ContratDto, ContratSaisieDto, DossierDto, FicheEnseignantDto, PIECES, PieceEnseignantDto, STATUTS_ENSEIGNANT, StatutEnseignant, TypePiece, etatContrat, manque } from './vacations.model';
import { VacationsService } from './vacations.service';

/** Fiche d'un enseignant : service de l'année, dossier, pièces, contrats et paiements. */
@Component({
  selector: 'app-enseignant-universite-detail',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent, LignesServiceComponent, ListeEtatsComponent],
  templateUrl: './enseignant-detail.component.html',
  styleUrls: ['../universite.scss'],
})
export class EnseignantUniversiteDetailComponent implements OnInit {
  annee: AnneeDto | null = null;
  fiche: FicheEnseignantDto | null = null;
  dossier: DossierDto | null = null;
  contrat: ContratSaisieDto | null = null;
  /** Contrat à arrêter, avec le dernier jour couvert et le motif. */
  arret: { contrat: ContratDto; dernierJour: string; motif: string } | null = null;
  typePiece: TypePiece = 'IDENTITE';
  envoi = false;
  erreur = '';
  readonly statuts = STATUTS_ENSEIGNANT;
  readonly codesStatut = Object.keys(STATUTS_ENSEIGNANT) as StatutEnseignant[];
  readonly pieces = PIECES;
  readonly codesPiece = Object.keys(PIECES) as TypePiece[];
  readonly etat = etatContrat;
  readonly manque = manque;
  private id = '';
  private readonly destruction = inject(DestroyRef);

  constructor(readonly service: VacationsService, readonly scolarite: ScolariteService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.route.paramMap.pipe(takeUntilDestroyed(this.destruction)).subscribe((p) => {
      this.id = p.get('id')!;
      this.fiche = null;
      this.charger();
    });
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.charger();
  }

  charger(): void {
    if (!this.annee) return;
    this.erreur = '';
    this.service.fiche(this.id, this.annee.id).subscribe({ next: (f) => (this.fiche = f), error: (e: Error) => (this.erreur = e.message) });
  }

  modifierDossier(): void {
    this.dossier = this.fiche?.dossier
      ? { ...this.fiche.dossier }
      : { statut: 'VACATAIRE', grade: null, diplome: null, organisme: null, adresse: null, paiement: null, heuresDues: null, heuresMax: null };
  }

  enregistrerDossier(): void {
    this.agir(this.service.enregistrerDossier(this.id, this.dossier!), () => (this.dossier = null));
  }

  deposer(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) this.agir(this.service.deposer(this.id, this.typePiece, fichier));
  }

  retirerPiece(p: PieceEnseignantDto): void {
    this.agir(confirmer(`Retirer « ${p.nom} » ?`, 'Retirer').pipe(switchMap(() => this.service.retirerPiece(p.id))));
  }

  nouveauContrat(): void {
    this.contrat = { objet: '', debut: '', fin: null, heures: null, taux: null };
  }

  creerContrat(): void {
    const c = this.contrat!;
    this.agir(this.service.creerContrat(this.id, { ...c, fin: c.fin || null }), () => (this.contrat = null));
  }

  deposerContrat(c: ContratDto, champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) this.agir(this.service.deposerContrat(c.id, fichier));
  }

  arreter(): void {
    const a = this.arret!;
    this.agir(this.service.arreterContrat(a.contrat.id, a.dernierJour, a.motif), () => (this.arret = null));
  }

  supprimer(c: ContratDto): void {
    this.agir(confirmer(`Supprimer le contrat ${c.numero} ?`, 'Supprimer').pipe(switchMap(() => this.service.supprimerContrat(c.id))));
  }

  private agir(action: Observable<void>, ensuite: () => void = () => undefined): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), () => {
      ensuite();
      this.charger();
    });
  }
}
