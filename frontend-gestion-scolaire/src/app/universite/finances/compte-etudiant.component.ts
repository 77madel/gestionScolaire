import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnInit, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { Observable, finalize, switchMap } from 'rxjs';
import { aujourdHui, decaler } from '../bornes-dates';
import { confirmer, demanderTexte, executer } from '../confirmation';
import { InscriptionDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import {
  EcheanceSaisieDto,
  LIBELLES_MODE,
  LIBELLES_REMISE,
  MODES_SAISIE,
  MONTANT_MAX,
  OperationDto,
  RemiseSaisie,
  STATUTS_REMISE,
  STATUT_NORMAL,
  TypeRemise,
  VersementSaisieDto,
  etatEcheance,
  sortie,
} from './finances.model';
import { FinancesService } from './finances.service';
import { SiDroitDirective } from '../droits/si-droit.directive';

type Formulaire = 'versement' | 'remise' | 'echeancier' | '';

/** Compte d'un étudiant : solde, échéancier, bourses et paiements (EF-FIN-02 à 08). */
@Component({
  selector: 'app-compte-etudiant',
  imports: [SiDroitDirective, DatePipe, DecimalPipe, FormsModule, FeatherModule],
  templateUrl: './compte-etudiant.component.html',
  styleUrls: ['../universite.scss'],
})
export class CompteEtudiantComponent implements OnInit {
  @Input({ required: true }) inscription!: InscriptionDto;
  /** Pas « change » : l'événement du même nom des champs de saisie remonterait jusqu'ici. */
  @Output() readonly modifiee = new EventEmitter<InscriptionDto>();
  formulaire: Formulaire = '';
  versement: VersementSaisieDto = { montant: 0, mode: 'ESPECES', reference: null, date: '', avance: false };
  remise: Omit<RemiseSaisie, 'inscription' | 'decision'> & { parPart: boolean; valeur: number | null; decision: File | null } = this.remiseVide();
  echeances: EcheanceSaisieDto[] = [];
  statuts: string[] = [];
  envoi = false;
  readonly jour = aujourdHui();
  readonly dateMin = decaler(aujourdHui(), { jours: -365 });
  readonly montantMax = MONTANT_MAX;
  readonly modes = LIBELLES_MODE;
  readonly codesMode = MODES_SAISIE;
  readonly typesRemise = LIBELLES_REMISE;
  readonly codesRemise = Object.keys(LIBELLES_REMISE) as TypeRemise[];
  readonly statutsRemise = STATUTS_REMISE;
  readonly etat = etatEcheance;
  readonly sortie = sortie;

  constructor(readonly scolarite: ScolariteService, readonly finances: FinancesService) {}

  ngOnInit(): void {
    // Sans cette liste, le statut reste affiché mais ne se change pas.
    if (this.scolarite.peut('FINANCES_VOIR')) this.finances.reglage().subscribe({ next: (r) => (this.statuts = r.statuts), error: () => (this.statuts = []) });
  }

  get modifiable(): boolean {
    return this.inscription.statut !== 'ANNULEE';
  }

  /** Une inscription validée ne change de statut que par la direction. */
  get statutModifiable(): boolean {
    return this.modifiable && this.scolarite.peut('INSCRIPTIONS_GERER') && this.statuts.some((s) => s !== this.inscription.statutTarif) && (this.scolarite.peut('INSCRIPTIONS_DEROGER') || this.inscription.statut === 'EN_ATTENTE');
  }

  get montreStatut(): boolean {
    return this.statutModifiable || this.inscription.statutTarif !== STATUT_NORMAL;
  }

  // --- Paiements ---

  ouvrirVersement(): void {
    this.versement = { montant: this.inscription.compte.reste, mode: 'ESPECES', reference: null, date: this.jour, avance: false };
    this.formulaire = 'versement';
  }

  get tropVerse(): number {
    return Math.max(0, (this.versement.montant || 0) - this.inscription.compte.reste);
  }

  enregistrerVersement(): void {
    const v = this.versement;
    // Les espèces se reçoivent le jour même : c'est la caisse du jour qui les compte.
    const saisie = { ...v, reference: v.reference?.trim() || null, date: v.mode === 'ESPECES' ? this.jour : v.date, avance: this.tropVerse > 0 && v.avance };
    this.executer(this.finances.verser(this.inscription.id, saisie));
  }

  annulerVersement(v: OperationDto): void {
    this.executer(
      demanderTexte(`Pourquoi annuler le paiement ${v.numero} ?`, 'Annuler le paiement', 500, 'Il reste visible dans le compte').pipe(
        switchMap((motif) => this.finances.annulerVersement(this.inscription.id, v.id, motif))
      )
    );
  }

  reporterAvance(): void {
    this.executer(
      confirmer("Utiliser l'avance de l'étudiant ?", "Utiliser l'avance", "L'argent versé en trop sur une autre inscription vient payer celle-ci.").pipe(
        switchMap(() => this.finances.reporterAvance(this.inscription.id))
      )
    );
  }

  changerStatut(liste: HTMLSelectElement): void {
    const statut = liste.value;
    // La liste revient à la valeur enregistrée ; elle ne change que si le serveur accepte.
    liste.value = this.inscription.statutTarif;
    this.executer(
      confirmer(`Appliquer les frais du statut « ${statut} » ?`, 'Appliquer', 'Le montant de cette inscription est recalculé.').pipe(
        switchMap(() => this.finances.changerStatut(this.inscription.id, statut))
      )
    );
  }

  // --- Bourses et remises ---

  ouvrirRemise(): void {
    this.remise = this.remiseVide();
    this.formulaire = 'remise';
  }

  get organismeExige(): boolean {
    return this.remise.type === 'BOURSE' || this.remise.type === 'PRISE_EN_CHARGE';
  }

  enregistrerRemise(): void {
    const { type, organisme, motif, parPart, valeur, decision } = this.remise;
    if (!decision) return;
    const id = this.inscription.id;
    this.executer(
      this.finances
        .saisirRemise({ inscription: id, type, organisme, motif, decision, pourcentage: parPart ? valeur : null, montant: parPart ? null : valeur })
        .pipe(switchMap(() => this.scolarite.inscription(id)))
    );
  }

  // --- Échéancier ---

  ouvrirEcheancier(): void {
    this.echeances = this.inscription.echeances.map(({ date, montant }) => ({ date, montant }));
    if (!this.echeances.length) this.ajouterEcheance();
    this.formulaire = 'echeancier';
  }

  ajouterEcheance(): void {
    this.echeances.push({ date: '', montant: Math.max(0, this.inscription.compte.du - this.totalEcheances) });
  }

  get totalEcheances(): number {
    return this.echeances.reduce((somme, e) => somme + (e.montant || 0), 0);
  }

  enregistrerEcheancier(): void {
    this.executer(this.finances.fixerEcheancier(this.inscription.id, this.echeances));
  }

  rendreEcheancier(): void {
    this.executer(
      confirmer("Revenir aux échéances de l'année ?", 'Confirmer', "L'échéancier propre à cet étudiant est effacé.").pipe(
        switchMap(() => this.finances.rendreEcheancier(this.inscription.id))
      )
    );
  }

  private remiseVide(): CompteEtudiantComponent['remise'] {
    return { type: 'BOURSE', parPart: true, valeur: null, pourcentage: null, montant: null, organisme: '', motif: '', decision: null };
  }

  private executer(action: Observable<InscriptionDto>): void {
    this.envoi = true;
    executer(action.pipe(finalize(() => (this.envoi = false))), (i) => {
      this.formulaire = '';
      this.modifiee.emit(i);
    });
  }
}
