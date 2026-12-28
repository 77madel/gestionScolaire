import { Injectable } from '@angular/core';
import { EMPTY, Observable, Subject, catchError, concatMap, from, of, tap, throwError } from 'rxjs';
import { AuthService, Role } from '@core';
import { estCoupure } from '../../core/utils/coupure.util';
import { FeuilleNotesDto, NoteSaisie, NotesEnregistreesDto } from './evaluations.model';
import { EvaluationsService } from './evaluations.service';

const NOUVEL_ESSAI_MS = 20_000;
const COPIES_JOURS = 15;

/** Note tapée que le serveur n'a pas encore acceptée ; refus : sa raison, jusqu'à ce que quelqu'un décide. */
export interface NoteEnAttente extends NoteSaisie {
  refus: string | null;
}

export interface FeuilleEnAttente {
  epreuveId: string;
  cours: string;
  notes: NoteEnAttente[];
}

/**
 * Garde chaque note sur l'appareil dès qu'elle est tapée, l'envoie, et ne l'oublie que quand le serveur l'a reçue : ni
 * une coupure, ni une page fermée ne la perdent (EF-EVA-05). Rien n'est partagé d'un compte à l'autre.
 */
@Injectable({ providedIn: 'root' })
export class NotesLocalesService {
  /** Réponses du serveur, pour la feuille ouverte. */
  readonly recues = new Subject<{ epreuveId: string; reponse: NotesEnregistreesDto }>();
  /** Vrai si le dernier envoi n'a pas atteint le serveur. */
  coupure = false;
  private envoiEnCours = false;
  private aRefaire = false;

  constructor(private service: EvaluationsService, private auth: AuthService) {
    window.addEventListener('online', () => this.envoyer());
    setInterval(() => this.envoyer(), NOUVEL_ESSAI_MS);
  }

  // --- Lecture, avec la dernière copie si la connexion manque ---

  /** Une page ouverte par l'enseignant reste lisible sans connexion, 15 jours au plus. */
  avecCopie<T>(page: string, lecture: Observable<T>): Observable<T> {
    const cle = this.cleCopie(page);
    return lecture.pipe(
      tap((valeur) => {
        if (this.auth.sessionValue?.role !== Role.ENSEIGNANT) return;
        this.oublierAnciennes();
        localStorage.setItem(cle, JSON.stringify({ le: Date.now(), valeur }));
      }),
      catchError((e) => {
        if (!estCoupure(e)) return throwError(() => e);
        const texte = localStorage.getItem(cle);
        return texte ? of((JSON.parse(texte) as { valeur: T }).valeur) : throwError(() => new Error('Pas de connexion, et cette page n’a pas été gardée sur cet appareil.'));
      })
    );
  }

  private oublierAnciennes(): void {
    const limite = Date.now() - COPIES_JOURS * 24 * 3600 * 1000;
    Object.keys(localStorage).filter((c) => c.startsWith(this.cleCopie('')) && (JSON.parse(localStorage.getItem(c) as string) as { le: number }).le < limite)
      .forEach((c) => localStorage.removeItem(c));
  }

  /** La copie suit les notes que le serveur vient d'accepter : leur version sert à la saisie suivante. */
  private suivre(epreuveId: string, reponse: NotesEnregistreesDto): void {
    const cle = this.cleCopie(`feuille.${epreuveId}`);
    const texte = localStorage.getItem(cle);
    if (!texte) return;
    const copie = JSON.parse(texte) as { le: number; valeur: FeuilleNotesDto };
    copie.valeur.lignes = copie.valeur.lignes.map((l) => reponse.lignes.find((r) => r.inscriptionId === l.inscriptionId) ?? l);
    localStorage.setItem(cle, JSON.stringify(copie));
  }

  private cleCopie(page: string): string {
    return `doniso.pages.${this.auth.sessionValue?.userId}.${page}`;
  }

  // --- Saisie ---

  get feuilles(): FeuilleEnAttente[] {
    const debut = this.cle('');
    return Object.keys(localStorage).filter((c) => c.startsWith(debut)).map((c) => JSON.parse(localStorage.getItem(c) as string) as FeuilleEnAttente);
  }

  notes(epreuveId: string): NoteEnAttente[] {
    const texte = localStorage.getItem(this.cle(epreuveId));
    return texte ? (JSON.parse(texte) as FeuilleEnAttente).notes : [];
  }

  garder(epreuveId: string, cours: string, note: NoteSaisie): void {
    this.ecrire(epreuveId, cours, [...this.notes(epreuveId).filter((n) => n.inscriptionId !== note.inscriptionId), { ...note, refus: null }]);
  }

  oublier(epreuveId: string, inscriptionId: string): void {
    const feuille = this.feuilles.find((f) => f.epreuveId === epreuveId);
    if (feuille) this.ecrire(epreuveId, feuille.cours, feuille.notes.filter((n) => n.inscriptionId !== inscriptionId));
  }

  /** Envoie tout ce qui attend, une épreuve après l'autre. */
  envoyer(): void {
    const feuilles = this.auth.sessionValue ? this.feuilles.filter((f) => f.notes.some((n) => !n.refus)) : [];
    if (!feuilles.length) return;
    if (this.envoiEnCours) {
      this.aRefaire = true;
      return;
    }
    this.envoiEnCours = true;
    from(feuilles).pipe(concatMap((f) => this.transmettre(f).pipe(catchError(() => EMPTY)))).subscribe({
      complete: () => {
        this.envoiEnCours = false;
        if (this.aRefaire) {
          this.aRefaire = false;
          this.envoyer();
        }
      },
    });
  }

  private transmettre(feuille: FeuilleEnAttente): Observable<NotesEnregistreesDto> {
    const envoyees = feuille.notes.filter((n) => !n.refus);
    return this.service.saisir(feuille.epreuveId, envoyees.map(({ inscriptionId, etat, valeur, version }) => ({ inscriptionId, etat, valeur, version }))).pipe(
      tap((reponse) => {
        this.coupure = false;
        this.ranger(feuille, envoyees, (n) => reponse.refus.find((r) => r.inscriptionId === n.inscriptionId)?.message ?? null, reponse);
        this.suivre(feuille.epreuveId, reponse);
        this.recues.next({ epreuveId: feuille.epreuveId, reponse });
      }),
      catchError((e: Error) => {
        this.coupure = estCoupure(e);
        // Notes verrouillées, année clôturée... : elles restent ici avec la raison. Session expirée : on réessaiera.
        if (!this.coupure && this.auth.sessionValue) {
          this.ranger(feuille, envoyees, () => e.message, null);
          this.recues.next({ epreuveId: feuille.epreuveId, reponse: { lignes: [], refus: [] } });
        }
        throw e;
      })
    );
  }

  /** Retire les notes reçues. Une note retapée pendant l'envoi reste, avec la nouvelle version du serveur. */
  private ranger(feuille: FeuilleEnAttente, envoyees: NoteEnAttente[], refus: (n: NoteEnAttente) => string | null, reponse: NotesEnregistreesDto | null): void {
    const restantes = this.notes(feuille.epreuveId).flatMap((n) => {
      const envoyee = envoyees.find((e) => e.inscriptionId === n.inscriptionId);
      if (!envoyee) return [n];
      const raison = refus(n);
      if (envoyee.etat !== n.etat || envoyee.valeur !== n.valeur) {
        return [{ ...n, version: raison ? n.version : (reponse?.lignes.find((l) => l.inscriptionId === n.inscriptionId)?.version ?? n.version) }];
      }
      return raison ? [{ ...n, refus: raison }] : [];
    });
    this.ecrire(feuille.epreuveId, feuille.cours, restantes);
  }

  private ecrire(epreuveId: string, cours: string, notes: NoteEnAttente[]): void {
    if (notes.length) localStorage.setItem(this.cle(epreuveId), JSON.stringify({ epreuveId, cours, notes }));
    else localStorage.removeItem(this.cle(epreuveId));
  }

  private cle(epreuveId: string): string {
    return `doniso.notes.${this.auth.sessionValue?.userId}.${epreuveId}`;
  }
}
