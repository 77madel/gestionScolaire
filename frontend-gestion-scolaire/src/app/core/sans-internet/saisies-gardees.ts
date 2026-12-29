import { EMPTY, Observable, Subject, catchError, concatMap, from, map, of, throwError } from 'rxjs';
import { AuthService } from '../service/auth.service';
import { estCoupure } from '../utils/coupure.util';
import { MemoireAppareil } from './memoire-appareil';

const NOUVEL_ESSAI_MS = 30_000;

/** refus : la réponse du serveur, quand la saisie ne peut pas partir telle quelle. */
export interface SaisieGardee { id: string; saisiLe: string; refus: string | null }

/** Garde chaque saisie sur l'appareil avant de l'envoyer, et ne l'oublie que lorsque le serveur l'a reçue. */
export abstract class SaisiesGardees<T extends SaisieGardee> {
  /** Une saisie est partie, ou attend un choix. */
  readonly change$ = new Subject<void>();
  protected readonly memoire: MemoireAppareil;
  private envoiEnCours = false;

  constructor(protected auth: AuthService, espace: string) {
    this.memoire = new MemoireAppareil(auth, espace);
    window.addEventListener('online', () => this.envoyer());
    setInterval(() => this.envoyer(), NOUVEL_ESSAI_MS);
  }

  /** De la plus ancienne à la plus récente. */
  get enAttente(): T[] {
    return this.memoire.noms('saisie.').map((n) => this.memoire.lire<T>(n)).filter((s): s is T => !!s).sort((a, b) => a.saisiLe.localeCompare(b.saisiLe));
  }

  /** Une copie de ce que le serveur a donné, pour les jours sans réseau. */
  protected avecCopie<R>(nom: string, lecture: Observable<R>): Observable<R> {
    return lecture.pipe(
      map((r) => {
        this.memoire.ecrire(nom, r);
        return r;
      }),
      catchError((e: Error) => {
        const copie = estCoupure(e) ? this.memoire.lire<R>(nom) : null;
        return copie ? of(copie) : throwError(() => (estCoupure(e) ? new Error('Pas de connexion, et cette page n’a pas été gardée sur cet appareil.') : e));
      })
    );
  }

  /** « garde » : pas de réseau, la saisie partira plus tard. */
  protected confier(saisie: T): Observable<'envoye' | 'garde'> {
    this.garder(saisie);
    this.change$.next();
    return this.transmettre(saisie).pipe(
      map(() => 'envoye' as const),
      catchError((e: Error) => {
        if (estCoupure(e)) return of('garde' as const);
        this.garder({ ...saisie, refus: e.message });
        return throwError(() => e);
      })
    );
  }

  envoyer(): void {
    const saisies = this.auth.sessionValue ? this.enAttente.filter((s) => !s.refus && this.peutPartir(s)) : [];
    if (this.envoiEnCours || !saisies.length || !navigator.onLine) return;
    this.envoiEnCours = true;
    from(saisies).pipe(
      concatMap((s) => this.transmettre(s).pipe(
        catchError((e: Error) => {
          // Toujours pas de connexion, ou session à rouvrir : on réessaiera.
          if (!estCoupure(e) && this.auth.sessionValue) this.garder({ ...s, refus: e.message });
          return EMPTY;
        })
      ))
    ).subscribe({ complete: () => { this.envoiEnCours = false; this.change$.next(); } });
  }

  reessayer(saisie: T): void {
    this.garder({ ...saisie, refus: null });
    this.envoyer();
    this.change$.next();
  }

  retirer(saisie: T): void {
    this.oublier(saisie);
    this.change$.next();
  }

  protected garder(saisie: T): void {
    this.memoire.ecrire(`saisie.${saisie.id}`, saisie);
  }

  /** Une correction faite pendant l'envoi ne disparaît pas avec lui. */
  protected oublier(saisie: T): void {
    if ((this.memoire.lire<T>(`saisie.${saisie.id}`)?.saisiLe ?? saisie.saisiLe) === saisie.saisiLe) this.memoire.effacer(`saisie.${saisie.id}`);
  }

  protected peutPartir(_saisie: T): boolean {
    return true;
  }

  /** Envoie, puis oublie ou garde selon la réponse. */
  protected abstract transmettre(saisie: T): Observable<unknown>;
}
