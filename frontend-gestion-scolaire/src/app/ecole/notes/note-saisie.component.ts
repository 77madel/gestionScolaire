import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, map, switchMap } from 'rxjs';
import {
  AnneeScolaireService, AuthService, ClasseFeuilleDto, ClasseService, ConflitNoteDto, EleveFeuilleDto, EvaluationService, FeuilleDto, FeuillesDto, NoteSaisieDto, NotesGardees, NotesHorsLigneService,
  Role, confirmer, estCoupure, executer,
} from '@core';
import Swal from 'sweetalert2';

interface Ligne { eleve: EleveFeuilleDto; valeur: number | null }

const TYPES: Record<string, string> = { DEVOIR: 'Devoir', INTERROGATION: 'Interrogation', COMPOSITION: 'Composition', EXAMEN: 'Examen' };

/** Notes d'une classe pour une évaluation, même sans internet. Un enseignant n'a que ses évaluations ; les autres choisissent d'abord la classe. */
@Component({
  selector: 'app-note-saisie',
  imports: [DatePipe, DecimalPipe, FormsModule, RouterLink, FeatherModule],
  templateUrl: './note-saisie.component.html',
  styleUrls: ['./note-saisie.component.scss'],
})
export class NoteSaisieComponent implements OnInit {
  readonly enseignant: boolean;
  classes: { id: string; nom: string }[] = [];
  donnees: FeuillesDto | null = null;
  classeId = '';
  evaluationId = '';
  feuille: FeuilleDto | null = null;
  lignes: Ligne[] = [];
  gardees: NotesGardees[] = [];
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
    return `${f.matiere}, ${(TYPES[f.type] ?? f.type).toLowerCase()} du ${f.date.split('-').reverse().join('/')}`;
  }

  get classe(): ClasseFeuilleDto | undefined {
    return this.donnees?.classes.find((c) => c.id === this.feuille?.classeId);
  }

  private ouvrir(f: FeuilleDto | null): void {
    this.feuille = f;
    this.evaluationId = f?.id ?? '';
    this.lignes = (this.classe?.eleves ?? []).map((eleve) => ({ eleve, valeur: this.connue(eleve.id) }));
  }

  /** Dernière note écrite : celle de l'appareil si elle n'est pas encore partie. */
  private connue(eleveId: string): number | null {
    const gardee = this.gardee?.notes.find((n) => n.eleveId === eleveId);
    return gardee ? gardee.valeur : this.feuille?.notes[eleveId] ?? null;
  }

  get gardee(): NotesGardees | undefined {
    return this.gardees.find((g) => g.id === this.feuille?.id);
  }

  invalide(l: Ligne): boolean {
    return l.valeur !== null && (l.valeur < 0 || l.valeur > (this.feuille?.bareme ?? 20) || Math.round(l.valeur * 100) !== l.valeur * 100);
  }

  changee(l: Ligne): boolean {
    return l.valeur !== this.connue(l.eleve.id);
  }

  get modifie(): boolean {
    return this.lignes.some((l) => this.changee(l));
  }

  get saisies(): number {
    return this.lignes.filter((l) => l.valeur !== null).length;
  }

  enregistrer(): void {
    const f = this.feuille as FeuilleDto;
    if (this.lignes.some((l) => this.invalide(l))) {
      Swal.fire({ icon: 'warning', title: 'Note à corriger', text: `Une note va de 0 à ${f.bareme}, avec deux chiffres au plus après la virgule.` });
      return;
    }
    const avant = (id: string): number | null => this.gardee?.notes.find((n) => n.eleveId === id)?.avant ?? f.notes[id] ?? null;
    const notes: NoteSaisieDto[] = this.lignes.map((l) => ({ eleveId: l.eleve.id, avant: avant(l.eleve.id), valeur: l.valeur })).filter((n) => n.valeur !== n.avant);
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

  /** Entrée passe à l'élève suivant. */
  suivant(evenement: Event): void {
    evenement.preventDefault();
    const champs = Array.from(document.querySelectorAll<HTMLInputElement>('.champ-note'));
    champs[champs.indexOf(evenement.target as HTMLInputElement) + 1]?.focus();
  }

  // --- Notes pas encore parties ---

  nom(g: NotesGardees, eleveId: string): string {
    const e = g.classe.eleves.find((x) => x.id === eleveId);
    return e ? `${e.prenom} ${e.nom}` : 'Élève parti';
  }

  valeur(g: NotesGardees, c: ConflitNoteDto): number | null {
    return g.notes.find((n) => n.eleveId === c.eleveId)?.valeur ?? null;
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
