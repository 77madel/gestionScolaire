import { DatePipe } from '@angular/common';
import { Component, OnDestroy, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Subscription, finalize } from 'rxjs';
import Swal from 'sweetalert2';
import { executer } from '../confirmation';
import {
  CorrectionDto, ETATS_NOTE, EtatNote, FeuilleNotesDto, ImportNotesDto, LigneNoteDto, STATUTS_CONTROLE, STATUTS_CORRECTION, decrireNote, lireNote, virgule,
} from './evaluations.model';
import { EvaluationsService } from './evaluations.service';
import { NotesLocalesService } from './notes-locales.service';

/** Une case de la feuille : ce que le serveur garde (ligne), et ce qui est tapé (etat, texte). */
export interface CaseNote {
  ligne: LigneNoteDto;
  etat: EtatNote;
  texte: string;
  /** Valeur impossible, pas envoyée ; ou raison du refus du serveur. */
  erreur: string;
  refusee: boolean;
  enAttente: boolean;
}

/** Saisie des notes d'une épreuve, enregistrée au fur et à mesure (EF-EVA-05 à 07 et 09). */
@Component({
  selector: 'app-feuille-notes',
  imports: [DatePipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './feuille-notes.component.html',
  styleUrls: ['../universite.scss', './evaluations.scss'],
})
export class FeuilleNotesComponent implements OnInit, OnDestroy {
  feuille: FeuilleNotesDto | null = null;
  cases: CaseNote[] = [];
  groupe = '';
  videsSeuls = false;
  erreur = '';
  correction: { case: CaseNote; etat: EtatNote; texte: string; motif: string } | null = null;
  import: { fichier: File; rapport: ImportNotesDto } | null = null;
  occupe = false;
  readonly etats = ETATS_NOTE;
  readonly statuts = STATUTS_CONTROLE;
  readonly statutsCorrection = STATUTS_CORRECTION;
  readonly virgule = virgule;
  readonly decrire = decrireNote;
  private readonly abonnement: Subscription;

  constructor(private service: EvaluationsService, readonly locales: NotesLocalesService, private route: ActivatedRoute) {
    this.abonnement = locales.recues.subscribe(({ epreuveId, reponse }) => {
      if (epreuveId === this.id) this.recevoir(reponse.lignes);
    });
  }

  ngOnInit(): void {
    this.charger();
  }

  ngOnDestroy(): void {
    this.abonnement.unsubscribe();
  }

  get id(): string {
    return this.route.snapshot.paramMap.get('id') as string;
  }

  nommer(c: CaseNote): string {
    return this.feuille?.anonyme ? c.ligne.matricule : `${c.ligne.nom} ${c.ligne.prenom}`;
  }

  get groupes(): string[] {
    return [...new Set(this.cases.flatMap((c) => c.ligne.groupes))].sort();
  }

  get affichees(): CaseNote[] {
    return this.cases.filter((c) => (!this.groupe || c.ligne.groupes.includes(this.groupe)) && (!this.videsSeuls || !c.ligne.etat));
  }

  get remplies(): number {
    return this.cases.filter((c) => c.ligne.etat).length;
  }

  get enAttente(): number {
    return this.cases.filter((c) => c.enAttente).length;
  }

  get enErreur(): number {
    return this.cases.filter((c) => c.erreur).length;
  }

  // --- Saisie ---

  changerEtat(c: CaseNote, etat: EtatNote): void {
    c.etat = etat;
    c.texte = '';
    this.enregistrer(c);
  }

  /** Appelé quand la case perd le curseur, ou avec Entrée. */
  enregistrer(c: CaseNote): void {
    const { valeur, erreur } = c.etat === 'NOTE' ? lireNote(c.texte, this.feuille?.epreuve.bareme ?? 0) : { valeur: null, erreur: '' };
    c.erreur = erreur;
    c.refusee = false;
    if (erreur) return;
    const etat = c.etat === 'NOTE' && valeur === null ? null : c.etat;
    if (etat === c.ligne.etat && valeur === c.ligne.valeur) {
      if (!c.enAttente) return;
    }
    this.locales.garder(this.id, this.feuille?.cours.intitule ?? '', { inscriptionId: c.ligne.inscriptionId, etat, valeur, version: c.ligne.version });
    c.enAttente = true;
    this.locales.envoyer();
  }

  /** Entrée passe à l'étudiant suivant, comme dans un tableur ; quitter la case l'enregistre. */
  suivante(evenement: Event): void {
    evenement.preventDefault();
    const cases = Array.from(document.querySelectorAll<HTMLInputElement>('input[data-note]'));
    const suivante = cases[cases.indexOf(evenement.target as HTMLInputElement) + 1];
    if (suivante) suivante.focus();
    else (evenement.target as HTMLInputElement).blur();
  }

  /** Remplace la note du serveur par la sienne, après un refus dû à une autre saisie. */
  maintenir(c: CaseNote): void {
    executer(this.service.feuille(this.id), (f) => {
      const ligne = f.lignes.find((l) => l.inscriptionId === c.ligne.inscriptionId);
      if (ligne) c.ligne = ligne;
      this.enregistrer(c);
    });
  }

  abandonner(c: CaseNote): void {
    this.locales.oublier(this.id, c.ligne.inscriptionId);
    executer(this.service.feuille(this.id), (f) => {
      const ligne = f.lignes.find((l) => l.inscriptionId === c.ligne.inscriptionId);
      Object.assign(c, this.versCase(ligne ?? c.ligne));
    });
  }

  private recevoir(lignes: LigneNoteDto[]): void {
    const attente = new Map(this.locales.notes(this.id).map((n) => [n.inscriptionId, n]));
    for (const c of this.cases) {
      const recue = lignes.find((l) => l.inscriptionId === c.ligne.inscriptionId);
      const locale = attente.get(c.ligne.inscriptionId);
      if (recue) c.ligne = recue;
      // Une case en cours de frappe n'est pas réécrite : seul son état change.
      c.enAttente = !!locale && !locale.refus;
      if (locale?.refus) Object.assign(c, { erreur: locale.refus, refusee: true });
    }
  }

  private charger(): void {
    this.locales.avecCopie(`feuille.${this.id}`, this.service.feuille(this.id)).subscribe({
      next: (f) => {
        this.feuille = f;
        this.cases = f.lignes.map((l) => this.versCase(l));
        for (const n of this.locales.notes(this.id)) {
          const c = this.cases.find((x) => x.ligne.inscriptionId === n.inscriptionId);
          if (c) Object.assign(c, { etat: n.etat ?? 'NOTE', texte: virgule(n.valeur), erreur: n.refus ?? '', refusee: !!n.refus, enAttente: !n.refus });
        }
        this.locales.envoyer();
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  private versCase(ligne: LigneNoteDto): CaseNote {
    return { ligne, etat: ligne.etat ?? 'NOTE', texte: virgule(ligne.valeur), erreur: '', refusee: false, enAttente: false };
  }

  // --- Classeur ---

  telechargerModele(): void {
    const f = this.feuille;
    if (f) this.service.telechargerModele(f.epreuve.id, `${f.cours.code}-${f.epreuve.date}`);
  }

  choisir(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) this.importer(fichier, false);
  }

  importer(fichier: File, appliquer: boolean): void {
    this.occupe = true;
    this.service.importer(this.id, fichier, appliquer).pipe(finalize(() => (this.occupe = false))).subscribe({
      next: (rapport) => {
        this.import = rapport.enregistre ? null : { fichier, rapport };
        if (rapport.enregistre) {
          Swal.fire({ icon: 'success', title: 'Notes importées', timer: 1500, showConfirmButton: false });
          this.charger();
        }
      },
      error: (e: Error) => Swal.fire({ icon: 'warning', title: 'Import impossible', text: e.message }),
    });
  }

  // --- Correction ---

  corriger(c: CaseNote): void {
    this.correction = { case: c, etat: c.ligne.etat ?? 'NOTE', texte: virgule(c.ligne.valeur), motif: '' };
  }

  get erreurCorrection(): string {
    const c = this.correction;
    if (!c || c.etat !== 'NOTE') return '';
    const { valeur, erreur } = lireNote(c.texte, this.feuille?.epreuve.bareme ?? 0);
    return erreur || (valeur === null ? 'Indiquez la note.' : '');
  }

  demander(): void {
    const c = this.correction;
    if (!c || !this.feuille) return;
    const valeur = c.etat === 'NOTE' ? lireNote(c.texte, this.feuille.epreuve.bareme).valeur : null;
    executer(this.service.demanderCorrection(this.id, { inscriptionId: c.case.ligne.inscriptionId, etat: c.etat, valeur, motif: c.motif }), (d: CorrectionDto) => {
      this.correction = null;
      c.case.ligne.correction = true;
      this.feuille?.corrections.unshift(d);
      Swal.fire({ icon: 'success', title: 'Demande envoyée', text: 'Le responsable pédagogique décide. La note ne change qu’avec son accord.' });
    });
  }
}
