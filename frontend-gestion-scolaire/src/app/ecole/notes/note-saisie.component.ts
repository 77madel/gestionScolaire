import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, map, switchMap } from 'rxjs';
import {
  AnneeScolaireService, AuthService, CelluleDto, ClasseFeuilleDto, ClasseService, ConflitNoteDto, EleveFeuilleDto, EvaluationService, FeuilleDto, FeuillesDto, NoteSaisieDto, NotesGardees, NotesHorsLigneService,
  Role, StatutNote, confirmer, estCoupure, executer,
} from '@core';
import Swal from 'sweetalert2';

interface Ligne { eleve: EleveFeuilleDto; statut: StatutNote; valeur: number | null }

const TYPES: Record<string, string> = { DEVOIR: 'Devoir', INTERROGATION: 'Interrogation', COMPOSITION: 'Composition', EXAMEN: 'Examen' };

const STATUTS: { valeur: StatutNote; libelle: string }[] = [
  { valeur: 'NOTE', libelle: 'Noté' }, { valeur: 'ABSENT_JUSTIFIE', libelle: 'Absent justifié' }, { valeur: 'ABSENT_NON_JUSTIFIE', libelle: 'Absent non justifié' }, { valeur: 'NON_NOTE', libelle: 'Non noté' },
];

/** Notes d'une classe pour une évaluation, même sans internet. Un enseignant n'a que ses évaluations ; les autres choisissent d'abord la classe. */
@Component({
  selector: 'app-note-saisie',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './note-saisie.component.html',
  styleUrls: ['./note-saisie.component.scss'],
})
export class NoteSaisieComponent implements OnInit {
  readonly statuts = STATUTS;
  readonly enseignant: boolean;
  classes: { id: string; nom: string }[] = [];
  donnees: FeuillesDto | null = null;
  classeId = '';
  evaluationId = '';
  feuille: FeuilleDto | null = null;
  lignes: Ligne[] = [];
  gardees: NotesGardees[] = [];
  /** Lignes du classeur que le serveur n’a pas comprises. */
  erreursClasseur: string[] = [];
  chargement = false;
  occupe = false;
  erreur = '';
  private readonly fin = inject(DestroyRef);

  constructor(private notes: NotesHorsLigneService, private annees: AnneeScolaireService, private classesService: ClasseService, private evaluations: EvaluationService, private route: ActivatedRoute, auth: AuthService) {
    this.enseignant = auth.sessionValue?.role === Role.ENSEIGNANT;
  }

  ngOnInit(): void {
    this.gardees = this.notes.enAttente;
    this.notes.change$.pipe(takeUntilDestroyed(this.fin)).subscribe(() => {
      const enCours = this.modifie || this.occupe;
      this.gardees = this.notes.enAttente;
      if (!enCours) this.charger();
    });
    this.notes.envoyer();
    const demandee = this.route.snapshot.queryParamMap.get('evaluationId') ?? '';
    if (this.enseignant) {
      this.charger(demandee);
      return;
    }
    this.annees.findActive().pipe(switchMap((a) => this.classesService.findByAnneeScolaire(a.id, { size: 200 })), map((p) => p.content)).subscribe({
      next: (c) => (this.classes = c),
      error: (e: Error) => (estCoupure(e) ? (this.classes = this.notes.classesGardees) : (this.erreur = e.message)),
    });
    if (demandee) executer(this.evaluations.findById(demandee), (e) => { this.classeId = e.classeId; this.charger(demandee); });
  }

  charger(evaluationId = this.evaluationId): void {
    if (!this.enseignant && !this.classeId) return;
    this.chargement = !this.donnees;
    this.erreur = '';
    const classe = this.enseignant ? '' : this.classeId;
    this.notes.feuilles(classe).pipe(finalize(() => (this.chargement = false))).subscribe({
      next: (d) => {
        if (!this.enseignant && classe !== this.classeId) return;
        this.donnees = d;
        if (this.enseignant) this.classes = d.classes;
        const f = d.feuilles.find((x) => x.id === evaluationId);
        if (f) this.classeId = f.classeId;
        this.ouvrir(f ?? null);
      },
      error: (e: Error) => { this.donnees = null; this.ouvrir(null); this.erreur = e.message; },
    });
  }

  changerClasse(id: string): void {
    this.siRienAPerdre(() => {
      this.classeId = id;
      this.ouvrir(null);
      if (!this.enseignant) { this.donnees = null; this.charger(''); }
    });
  }

  changerEvaluation(id: string): void {
    this.siRienAPerdre(() => this.ouvrir(this.donnees?.feuilles.find((f) => f.id === id) ?? null));
  }

  private siRienAPerdre(action: () => void): void {
    if (this.modifie) confirmer('Quitter sans enregistrer ?', 'Quitter', 'Les notes que vous venez de taper seront perdues.').subscribe(action);
    else action();
  }

  /** Les évaluations de la classe, les périodes les plus récentes d'abord. */
  get periodes(): { nom: string; feuilles: FeuilleDto[] }[] {
    const periodes = new Map<string, FeuilleDto[]>();
    for (const f of this.donnees?.feuilles.filter((x) => x.classeId === this.classeId) ?? []) periodes.set(f.periode, [...(periodes.get(f.periode) ?? []), f]);
    return [...periodes].map(([nom, feuilles]) => ({ nom, feuilles }));
  }

  libelle(f: FeuilleDto): string {
    return `${f.matiere}, ${(TYPES[f.type] ?? f.type).toLowerCase()} du ${f.date.split('-').reverse().join('/')}${f.libelle ? `, ${f.libelle}` : ''}`;
  }

  get classe(): ClasseFeuilleDto | undefined {
    return this.donnees?.classes.find((c) => c.id === this.feuille?.classeId);
  }

  private ouvrir(f: FeuilleDto | null): void {
    this.feuille = f;
    this.evaluationId = f?.id ?? '';
    this.erreursClasseur = [];
    this.lignes = (this.classe?.eleves ?? []).map((eleve) => {
      const connue = this.connue(eleve.id);
      return { eleve, statut: connue?.statut ?? 'NOTE', valeur: connue?.valeur ?? null };
    });
  }

  /** Dernière note écrite : celle de l'appareil si elle n'est pas encore partie. */
  private connue(eleveId: string): CelluleDto | null {
    const gardee = this.gardee?.notes.find((n) => n.eleveId === eleveId);
    return gardee ? gardee.note : this.feuille?.notes[eleveId] ?? null;
  }

  get gardee(): NotesGardees | undefined {
    return this.gardees.find((g) => g.id === this.feuille?.id);
  }

  invalide(l: Ligne): boolean {
    return l.valeur !== null && (l.valeur < 0 || l.valeur > (this.feuille?.bareme ?? 20) || Math.abs(Math.round(l.valeur * 100) - l.valeur * 100) > 1e-6);
  }

  changee(l: Ligne): boolean {
    return !this.pareilles(this.cellule(l), this.connue(l.eleve.id));
  }

  /** Une case vide n'est pas un zéro : elle reste à remplir. */
  private cellule(l: Ligne): CelluleDto | null {
    if (l.statut !== 'NOTE') return { statut: l.statut, valeur: null };
    return l.valeur === null ? null : { statut: 'NOTE', valeur: l.valeur };
  }

  private pareilles(a: CelluleDto | null, b: CelluleDto | null): boolean {
    return a?.statut === b?.statut && (a?.valeur ?? null) === (b?.valeur ?? null);
  }

  changerStatut(l: Ligne, statut: StatutNote): void {
    l.statut = statut;
    if (statut !== 'NOTE') l.valeur = null;
  }

  get modifie(): boolean {
    return this.lignes.some((l) => this.changee(l));
  }

  get saisies(): number {
    return this.lignes.filter((l) => this.cellule(l)).length;
  }

  enregistrer(): void {
    const f = this.feuille as FeuilleDto;
    if (this.lignes.some((l) => this.invalide(l))) {
      Swal.fire({ icon: 'warning', title: 'Note à corriger', text: `Une note va de 0 à ${f.bareme}, avec deux chiffres au plus après la virgule.` });
      return;
    }
    const avant = (id: string): CelluleDto | null => {
      const gardee = this.gardee?.notes.find((n) => n.eleveId === id);
      return gardee ? gardee.avant : f.notes[id] ?? null;
    };
    const notes: NoteSaisieDto[] = this.lignes.map((l) => ({ eleveId: l.eleve.id, avant: avant(l.eleve.id), note: this.cellule(l) })).filter((n) => !this.pareilles(n.note, n.avant));
    if (!notes.length) {
      if (this.gardee) this.notes.retirer(this.gardee);
      return;
    }
    this.occupe = true;
    executer(this.notes.enregistrer(f, this.classe as ClasseFeuilleDto, notes).pipe(finalize(() => { this.occupe = false; this.gardees = this.notes.enAttente; })), (r) => {
      this.gardees = this.notes.enAttente;
      this.occupe = false;
      this.charger();
      if (r === 'conflit') return;
      Swal.fire({
        icon: 'success', title: r === 'envoye' ? 'Notes enregistrées' : 'Notes gardées sur cet appareil', timer: r === 'envoye' ? 1500 : undefined, showConfirmButton: r !== 'envoye',
        text: r === 'envoye' ? '' : 'Il n’y a pas de connexion. Les notes partiront toutes seules dès qu’elle revient.',
      });
    });
  }

  // --- Classeur et papier ---

  modele(): void {
    this.notes.modele(this.feuille as FeuilleDto, this.classe?.nom ?? '');
  }

  ficheVierge(): void {
    this.notes.ficheVierge(this.classeId, this.classes.find((c) => c.id === this.classeId)?.nom ?? '');
  }

  /** Le classeur remplit la page ; rien n'est enregistré avant le bouton. */
  importer(champ: HTMLInputElement): void {
    const fichier = champ.files?.[0], f = this.feuille;
    champ.value = '';
    if (!fichier || !f) return;
    this.occupe = true;
    executer(this.notes.lire(f.id, fichier).pipe(finalize(() => (this.occupe = false))), (lu) => {
      if (this.feuille?.id !== f.id) return;
      this.erreursClasseur = lu.erreurs;
      let remplies = 0;
      for (const l of this.lignes) {
        const c = lu.notes[l.eleve.id];
        if (!c) continue;
        l.statut = c.statut;
        l.valeur = c.valeur;
        remplies++;
      }
      Swal.fire({ icon: remplies ? 'success' : 'warning', title: `${remplies} note${remplies > 1 ? 's lues' : ' lue'} dans le classeur`, text: remplies ? 'Relisez-les, puis enregistrez.' : '' });
    });
  }

  /** Entrée passe à l'élève suivant. */
  suivant(evenement: Event): void {
    evenement.preventDefault();
    const champs = Array.from(document.querySelectorAll<HTMLInputElement>('.champ-note:enabled'));
    champs[champs.indexOf(evenement.target as HTMLInputElement) + 1]?.focus();
  }

  // --- Notes pas encore parties ---

  nom(g: NotesGardees, eleveId: string): string {
    const e = g.classe.eleves.find((x) => x.id === eleveId);
    return e ? `${e.prenom} ${e.nom}` : 'Élève parti';
  }

  /** « 12,5 », « absent justifié » ou « aucune note ». */
  ecrite(c: CelluleDto | null | undefined): string {
    if (!c) return 'aucune note';
    return c.statut === 'NOTE' ? (c.valeur ?? 0).toLocaleString('fr-FR') : (STATUTS.find((s) => s.valeur === c.statut)?.libelle ?? c.statut).toLowerCase();
  }

  mienne(g: NotesGardees, c: ConflitNoteDto): CelluleDto | null {
    return g.notes.find((n) => n.eleveId === c.eleveId)?.note ?? null;
  }

  trancher(g: NotesGardees, c: ConflitNoteDto, laMienne: boolean): void {
    executer(this.notes.trancher(g, c, laMienne), () => undefined);
  }

  reessayer(g: NotesGardees): void {
    this.notes.reessayer(g);
  }

  retirer(g: NotesGardees): void {
    confirmer('Retirer ces notes ?', 'Retirer', 'Elles ne seront pas envoyées à l’école.').subscribe(() => this.notes.retirer(g));
  }
}
