import { DatePipe } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import Swal from 'sweetalert2';
import { Bornes, aujourdHui } from '../bornes-dates';
import { ChoixAnneeComponent } from '../choix-annee.component';
import { confirmer, executer } from '../confirmation';
import { AnneeDto, AttenduDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';

export type EtatReinscription = 'A_DECIDER' | 'CODE_A_REMETTRE' | 'ATTENDUE' | 'DEPASSEE' | 'CONFIRMEE' | 'INSCRIT';

const ETATS: Record<EtatReinscription, { libelle: string; badge: string }> = {
  A_DECIDER: { libelle: 'À décider', badge: 'badge-statut badge-statut--gris' },
  CODE_A_REMETTRE: { libelle: 'Code à remettre', badge: 'badge-statut badge-statut--orange' },
  ATTENDUE: { libelle: "Attend l'étudiant", badge: 'badge-statut badge-statut--bleu' },
  DEPASSEE: { libelle: 'Délai dépassé', badge: 'badge-statut badge-statut--rouge' },
  CONFIRMEE: { libelle: 'Confirmée en ligne', badge: 'badge-statut badge-statut--vert' },
  INSCRIT: { libelle: 'Inscrit par la scolarité', badge: 'badge-statut badge-statut--vert' },
};

/** Où en est la réinscription d'un étudiant. Une inscription annulée ramène à la décision. */
export function etatReinscription(a: AttenduDto): EtatReinscription {
  if (a.inscriptionId) return a.confirmee ? 'CONFIRMEE' : 'INSCRIT';
  if (!a.reinscriptionId || a.confirmee) return 'A_DECIDER';
  if ((a.limite ?? '') < aujourdHui()) return 'DEPASSEE';
  return a.codeRemis ? 'ATTENDUE' : 'CODE_A_REMETTRE';
}

/** La scolarité décide des passages et redoublements, puis remet à chacun son code (EF-INS-05). */
@Component({
  selector: 'app-reinscriptions',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule, ChoixAnneeComponent],
  templateUrl: './reinscriptions.component.html',
  styleUrls: ['../universite.scss'],
})
export class ReinscriptionsComponent implements OnInit {
  annee: AnneeDto | null = null;
  attendus: AttenduDto[] = [];
  chargement = false;
  enregistrement = false;
  erreur = '';
  adresse = '';
  copiee = false;
  recherche = '';
  formationId = '';
  etat: EtatReinscription | '' = '';
  choisis = new Set<AttenduDto>();
  saisie: { passage: boolean | null; decision: string; limite: string } = { passage: null, decision: '', limite: '' };
  bornes: Bornes = { min: '', max: '' };
  readonly etats = ETATS;
  readonly codesEtat = Object.keys(ETATS) as EtatReinscription[];
  readonly etatDe = etatReinscription;

  constructor(readonly scolarite: ScolariteService) {}

  ngOnInit(): void {
    this.scolarite.adressePublique().subscribe({
      next: (a) => (this.adresse = `${window.location.origin}/#/reinscription/${a.identifiant}`),
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  get modifiable(): boolean {
    return this.scolarite.peut('INSCRIPTIONS_GERER') && this.annee?.etat === 'OUVERTE';
  }

  get formations(): { id: string; intitule: string }[] {
    return [...new Map(this.attendus.map((a) => [a.formationId, a.formationIntitule]))].map(([id, intitule]) => ({ id, intitule }));
  }

  get lignes(): AttenduDto[] {
    const mot = this.recherche.trim().toLowerCase();
    return this.attendus.filter(
      (a) =>
        (!this.formationId || a.formationId === this.formationId) &&
        (!this.etat || etatReinscription(a) === this.etat) &&
        `${a.nom} ${a.prenom} ${a.nom} ${a.matricule}`.toLowerCase().includes(mot)
    );
  }

  changerAnnee(annee: AnneeDto): void {
    this.annee = annee;
    this.bornes = { min: aujourdHui(), max: annee.dateFin };
    this.saisie = { passage: null, decision: '', limite: '' };
    this.formationId = '';
    this.charger();
  }

  // --- Sélection ---

  selectionnable(a: AttenduDto): boolean {
    return this.modifiable && !a.inscriptionId;
  }

  basculer(a: AttenduDto): void {
    if (!this.choisis.delete(a)) this.choisis.add(a);
  }

  get tousChoisis(): boolean {
    const possibles = this.lignes.filter((a) => this.selectionnable(a));
    return possibles.length > 0 && possibles.every((a) => this.choisis.has(a));
  }

  basculerTous(): void {
    this.choisis = this.tousChoisis ? new Set() : new Set(this.lignes.filter((a) => this.selectionnable(a)));
  }

  /** Changer le filtre vide la sélection : on ne décide pas pour des étudiants qu'on ne voit plus. */
  filtrer(): void {
    this.choisis = new Set();
  }

  /** Réinscriptions décidées parmi les étudiants choisis : elles seules reçoivent un code. */
  get decidees(): AttenduDto[] {
    return [...this.choisis].filter((a) => ['CODE_A_REMETTRE', 'ATTENDUE'].includes(etatReinscription(a)));
  }

  // --- Actions ---

  autoriser(): void {
    const { passage, decision, limite } = this.saisie;
    if (!this.annee || passage === null) return;
    this.enregistrement = true;
    this.erreur = '';
    this.scolarite
      .autoriserReinscriptions({
        anneeId: this.annee.id, passage, decision, limite,
        etudiants: [...this.choisis].map((a) => ({ eleveId: a.eleveId, formationId: a.formationId })),
      })
      .pipe(finalize(() => (this.enregistrement = false)))
      .subscribe({ next: (a) => this.afficher(a), error: (e: Error) => (this.erreur = e.message) });
  }

  telechargerCodes(): void {
    const ids = this.decidees.map((a) => a.reinscriptionId as string);
    const suite = () => this.scolarite.telechargerCodes(ids, () => this.charger());
    if (!this.decidees.some((a) => a.codeRemis)) return suite();
    executer(confirmer('Refaire les codes ?', 'Refaire les codes', 'Certains étudiants ont déjà un code : il ne fonctionnera plus.'), suite);
  }

  nouveauCode(a: AttenduDto): void {
    const id = a.reinscriptionId as string;
    executer(
      confirmer(`Donner un code à ${a.prenom} ${a.nom} ?`, 'Donner un code', a.codeRemis ? "L'ancien code ne fonctionnera plus." : '').pipe(
        switchMap(() => this.scolarite.nouveauCodeReinscription(id))
      ),
      (acces) => {
        Swal.fire({ icon: 'success', title: acces.code, text: `Code d'accès du matricule ${acces.numero}. Notez-le : il ne sera plus affiché.` });
        this.charger();
      }
    );
  }

  retirer(a: AttenduDto): void {
    executer(
      confirmer(`Retirer la décision pour ${a.prenom} ${a.nom} ?`, 'Retirer', "L'étudiant ne pourra plus se réinscrire en ligne.").pipe(
        switchMap(() => this.scolarite.retirerReinscription(a.reinscriptionId as string))
      ),
      () => this.charger()
    );
  }

  copier(): void {
    navigator.clipboard?.writeText(this.adresse).then(() => (this.copiee = true));
  }

  private charger(): void {
    if (!this.annee) return;
    this.chargement = true;
    this.erreur = '';
    this.scolarite
      .attendus(this.annee.id)
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({ next: (a) => this.afficher(a), error: (e: Error) => (this.erreur = e.message) });
  }

  private afficher(attendus: AttenduDto[]): void {
    this.attendus = attendus;
    this.choisis = new Set();
  }
}
