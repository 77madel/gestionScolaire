import { DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, Output } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import {
  AnneeScolaireDto, AuthService, DroitsEcoleService, FORMULAIRE, FRAIS, FraisService, REMISES, RemiseDto, RemiseSaisieDto, RemisesEleveDto, Role, STATUTS_REMISE, SituationPaiementDto, TrancheDto, cles,
  confirmer, demanderTexte, estPriseEnCharge, executer, somme,
} from '@core';
import { TranchesComponent } from './tranches.component';

/** Ce qui est convenu avec une famille : réductions, prises en charge, dates de paiement et rappels. */
@Component({
  selector: 'app-accords-eleve',
  imports: [FORMULAIRE, DecimalPipe, FeatherModule, TranchesComponent],
  templateUrl: './accords-eleve.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class AccordsEleveComponent implements OnChanges {
  @Input({ required: true }) situation!: SituationPaiementDto;
  @Input({ required: true }) annee!: AnneeScolaireDto;
  @Output() modifie = new EventEmitter<void>();

  readonly frais = FRAIS;
  readonly types = REMISES;
  readonly listeTypes = cles(REMISES);
  readonly statuts = STATUTS_REMISE;
  readonly priseEnCharge = estPriseEnCharge;
  readonly direction: boolean;
  readonly regle: boolean;

  accords: RemisesEleveDto | null = null;
  saisie: RemiseSaisieDto | null = null;
  tranches: TrancheDto[] | null = null;
  enCours = false;

  constructor(private service: FraisService, droits: DroitsEcoleService, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
    this.regle = droits.peut('TARIFS_GERER');
  }

  ngOnChanges(): void {
    this.saisie = this.tranches = null;
    this.service.remisesDeLEleve(this.inscription).subscribe({ next: (a) => (this.accords = a), error: () => (this.accords = null) });
  }

  private get inscription(): string {
    return this.situation.inscriptionId as string;
  }

  get postes() {
    return this.situation.postes.filter((p) => p.reste > 0);
  }

  /** Scolarité à la charge de la famille : c'est elle qui se découpe. */
  get scolarite(): number {
    return this.situation.postes.find((p) => p.type === 'TRANCHE_SCOLARITE')?.du ?? 0;
  }

  // --- Réductions ---

  nouvelle(fratrie = false): void {
    const frais = this.postes.find((p) => p.type === 'TRANCHE_SCOLARITE')?.type ?? this.postes[0].type;
    this.saisie = { inscriptionId: this.inscription, type: fratrie ? 'FRATRIE' : 'REMISE', frais, montant: fratrie ? (this.accords?.proposition ?? null) : null, organisme: null, motif: fratrie ? 'Frères et sœurs inscrits' : '' };
  }

  plafond(s: RemiseSaisieDto): number {
    return this.postes.find((p) => p.type === s.frais)?.reste ?? 0;
  }

  get proposerFratrie(): boolean {
    const a = this.accords;
    return !!a?.proposition && !!this.postes.length && !a.remises.some((r) => r.type === 'FRATRIE' && (r.statut === 'DEMANDEE' || r.statut === 'ACCORDEE'));
  }

  demander(): void {
    this.enCours = true;
    executer(this.service.demanderRemise(this.saisie as RemiseSaisieDto).pipe(finalize(() => (this.enCours = false))), () => this.modifie.emit());
  }

  retirer(r: RemiseDto): void {
    executer(demanderTexte(`Retirer « ${REMISES[r.type]} » ?`, 'Retirer', 300, 'Motif').pipe(switchMap((motif) => this.service.repondreRemise(r.id, 'retirer', motif))), () => this.modifie.emit());
  }

  // --- Dates de paiement ---

  convenir(): void {
    this.tranches = this.situation.echeances.filter((e) => e.type === 'TRANCHE_SCOLARITE').map((e) => ({ libelle: e.libelle, dateEcheance: e.dateEcheance, montant: e.montant }));
  }

  get ecart(): boolean {
    return somme((this.tranches ?? []).map((t) => t.montant)) !== this.scolarite;
  }

  enregistrerTranches(): void {
    this.enCours = true;
    executer(this.service.convenir(this.inscription, this.tranches ?? []).pipe(finalize(() => (this.enCours = false))), () => this.modifie.emit());
  }

  reprendreLaClasse(): void {
    executer(confirmer('Revenir aux dates de la classe ?', 'Revenir', "L'accord avec cette famille est effacé.").pipe(switchMap(() => this.service.convenir(this.inscription, []))), () => this.modifie.emit());
  }

  basculerRappels(): void {
    executer(this.service.suspendreRappels(this.inscription, !this.situation.rappelsSuspendus), (s) => (this.situation = s));
  }
}
