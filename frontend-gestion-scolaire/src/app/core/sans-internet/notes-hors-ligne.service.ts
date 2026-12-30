import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { executer } from '../formulaire/confirmation';
import { montrerDocument, telecharger } from '../formulaire/fichiers';
import { AuthService } from '../service/auth.service';
import { maintenant } from './memoire-appareil';
import { SaisieGardee, SaisiesGardees } from './saisies-gardees';
import { ClasseFeuilleDto, ConflitNoteDto, FeuilleDto, FeuilleEnregistreeDto, FeuillesDto, NoteSaisieDto, NotesLuesDto } from './sans-internet.model';

/** Notes d'une évaluation que le serveur n'a pas encore toutes acceptées. */
export interface NotesGardees extends SaisieGardee {
  feuille: FeuilleDto;
  classe: ClasseFeuilleDto;
  notes: NoteSaisieDto[];
  /** Notes changées par quelqu'un d'autre : la personne choisit. */
  conflits: ConflitNoteDto[];
}

/** Notes des écoles, même sans réseau (NOT-01). Une note changée par quelqu'un d'autre n'est jamais écrasée en silence (règle 28). */
@Injectable({ providedIn: 'root' })
export class NotesHorsLigneService extends SaisiesGardees<NotesGardees> {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/notes/feuilles`;

  constructor(auth: AuthService) {
    super(auth, 'notes');
  }

  /** Sans classe : toutes les évaluations de l'enseignant connecté. Seule la dernière classe ouverte reste sur l'appareil. */
  feuilles(classeId = ''): Observable<FeuillesDto> {
    const nom = `feuilles.${classeId}`;
    return this.avecCopie(nom, this.http.get<FeuillesDto>(this.base, { params: classeId ? { classeId } : {} }).pipe(
      tap(() => this.memoire.noms('feuilles.').filter((n) => n !== nom).forEach((n) => this.memoire.effacer(n)))
    ));
  }

  /** Classes déjà ouvertes sur cet appareil. */
  get classesGardees(): ClasseFeuilleDto[] {
    return this.memoire.noms('feuilles.').flatMap((n) => this.memoire.lire<FeuillesDto>(n)?.classes ?? []);
  }

  gardees(evaluationId: string): NotesGardees | null {
    return this.memoire.lire<NotesGardees>(`saisie.${evaluationId}`);
  }

  enregistrer(feuille: FeuilleDto, classe: ClasseFeuilleDto, notes: NoteSaisieDto[]): Observable<'envoye' | 'garde' | 'conflit'> {
    return this.confier({ id: feuille.id, feuille, classe, notes, conflits: [], saisiLe: maintenant(), refus: null }).pipe(
      map((r) => (r === 'envoye' && this.gardees(feuille.id)?.conflits.length ? 'conflit' : r))
    );
  }

  /** La personne a vu les deux notes : elle garde la sienne, ou l'autre. */
  trancher(gardees: NotesGardees, conflit: ConflitNoteDto, garderLaMienne: boolean): Observable<void> {
    const note = gardees.notes.filter((n) => n.eleveId === conflit.eleveId);
    const suite = { ...gardees, notes: gardees.notes.filter((n) => n.eleveId !== conflit.eleveId), conflits: gardees.conflits.filter((c) => c !== conflit) };
    const ranger = (): void => {
      if (suite.notes.length) this.garder(suite);
      else this.oublier(suite);
      this.change$.next();
    };
    if (!garderLaMienne) {
      ranger();
      return new Observable((o) => { o.next(); o.complete(); });
    }
    return this.http.post<FeuilleEnregistreeDto>(`${this.base}/${gardees.id}`, { notes: note, remplacer: true }).pipe(tap((r) => this.noter(r.feuille)), map(ranger));
  }

  // --- Classeur et papier : avec internet seulement ---

  modele(f: FeuilleDto, classe: string): void {
    executer(this.http.get(`${this.base}/${f.id}/excel`, { responseType: 'blob' }), (b) => telecharger(b, `notes-${classe}-${f.matiere}.xlsx`));
  }

  lire(evaluationId: string, fichier: File): Observable<NotesLuesDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<NotesLuesDto>(`${this.base}/${evaluationId}/excel`, corps);
  }

  ficheVierge(classeId: string, classe: string): void {
    executer(this.http.get(`${this.base}/fiche-vierge/${classeId}`, { responseType: 'blob' }), (b) => montrerDocument(b, `fiche-de-notes-${classe}.pdf`));
  }

  protected override peutPartir(s: NotesGardees): boolean {
    return !s.conflits.length;
  }

  protected override transmettre(s: NotesGardees): Observable<FeuilleEnregistreeDto> {
    return this.http.post<FeuilleEnregistreeDto>(`${this.base}/${s.id}`, { notes: s.notes, remplacer: false }).pipe(
      tap((r) => {
        this.noter(r.feuille);
        this.oublier(s);
        if (r.conflits.length && !this.gardees(s.id)) {
          this.garder({ ...s, feuille: r.feuille, conflits: r.conflits, notes: s.notes.filter((n) => r.conflits.some((c) => c.eleveId === n.eleveId)) });
        }
        this.change$.next();
      })
    );
  }

  /** La copie de l'appareil connaît les notes qui viennent de partir. */
  private noter(feuille: FeuilleDto): void {
    for (const nom of this.memoire.noms('feuilles.')) {
      const copie = this.memoire.lire<FeuillesDto>(nom);
      if (copie) this.memoire.ecrire(nom, { ...copie, feuilles: copie.feuilles.map((f) => (f.id === feuille.id ? feuille : f)) });
    }
  }
}
