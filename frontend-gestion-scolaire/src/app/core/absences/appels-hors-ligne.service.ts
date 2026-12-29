import { Injectable } from '@angular/core';
import { EMPTY, Observable, Subject, catchError, concatMap, from, map, of, tap, throwError } from 'rxjs';
import { aujourdhui } from '../frais/frais.model';
import { AuthService } from '../service/auth.service';
import { estCoupure } from '../utils/coupure.util';
import { AbsencesEcoleService } from './absences-ecole.service';
import { AppelFaitDto, AppelLocal, AppelsDto, CoursAppelDto, EleveAppelDto, MarqueDto, ResultatAppelDto, cleAppel } from './absences.model';

const NOUVEL_ESSAI_MS = 30_000;
/** Une semaine de cours et de listes reste sur l'appareil (ABS-01, fonctionnement sans internet pendant 7 jours). */
const JOURS_GARDES = 8;

/** Heure locale sans fuseau, comme celles du serveur. */
const maintenant = (): string => {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 19);
};

/**
 * Appel des écoles : il se fait même sans réseau, puis part dès que la connexion revient. Le serveur reconnaît un appel déjà reçu.
 * Si quelqu'un d'autre a fait le même appel autrement, les deux restent visibles jusqu'à ce qu'une personne choisisse (règle 28).
 */
@Injectable({ providedIn: 'root' })
export class AppelsHorsLigneService {
  /** Un appel est parti, ou attend un choix. */
  readonly change$ = new Subject<void>();
  private envoiEnCours = false;

  constructor(private service: AbsencesEcoleService, private auth: AuthService) {
    window.addEventListener('online', () => this.envoyer());
    setInterval(() => this.envoyer(), NOUVEL_ESSAI_MS);
  }

  /** Les appels de ce jour. Sans classe, ceux de l'enseignant connecté : sa semaine est gardée d'avance. */
  duJour(date: string, classeId = ''): Observable<AppelsDto> {
    const semaine = !classeId && date >= aujourdhui();
    const cle = semaine ? 'semaine' : `jour.${classeId}.${date}`;
    return this.service.appels(semaine ? aujourdhui() : date, semaine ? JOURS_GARDES : 1, classeId).pipe(
      tap((a) => { this.oublierAnciens(); this.ecrire(cle, a); }),
      catchError((e: Error) => {
        const copie = estCoupure(e) ? this.lire<AppelsDto>(cle) : null;
        return copie ? of(copie) : throwError(() => (estCoupure(e) ? new Error('Pas de connexion, et ce jour n’a pas été gardé sur cet appareil.') : e));
      }),
      map((a) => ({ ...a, cours: a.cours.filter((c) => c.date === date), fermes: a.fermes.filter((f) => f.debut <= date && f.fin >= date) }))
    );
  }

  local(cours: CoursAppelDto): AppelLocal | null {
    return this.lire<AppelLocal>(`appel.${cleAppel(cours)}`);
  }

  /** Appels que le serveur n'a pas encore, du plus ancien au plus récent. */
  get enAttente(): AppelLocal[] {
    return this.cles('appel.').map((c) => this.lire<AppelLocal>(c)).filter((a): a is AppelLocal => !!a).sort((a, b) => a.saisiLe.localeCompare(b.saisiLe));
  }

  /** « garde » : pas de réseau, l'appel partira plus tard. */
  enregistrer(cours: CoursAppelDto, eleves: EleveAppelDto[], marques: MarqueDto[]): Observable<'envoye' | 'garde' | 'conflit'> {
    const appel: AppelLocal = { cours, eleves, marques, version: cours.appel?.version ?? 0, saisiLe: maintenant(), autre: null, refus: null };
    this.garder(appel);
    return this.transmettre(appel).pipe(
      map((r) => (r.conflit ? ('conflit' as const) : ('envoye' as const))),
      catchError((e: Error) => {
        if (estCoupure(e)) return of('garde' as const);
        this.oublier(appel);
        return throwError(() => e);
      })
    );
  }

  /** La personne a vu les deux appels : elle garde le sien, ou l'autre. */
  trancher(appel: AppelLocal, garderLeMien: boolean): Observable<void> {
    if (!garderLeMien) {
      this.oublier(appel);
      this.change$.next();
      return of(undefined);
    }
    return this.transmettre(appel, true).pipe(map(() => undefined));
  }

  oublier(appel: AppelLocal): void {
    localStorage.removeItem(this.cle(`appel.${cleAppel(appel.cours)}`));
  }

  envoyer(): void {
    const appels = this.auth.sessionValue ? this.enAttente.filter((a) => !a.autre && !a.refus) : [];
    if (this.envoiEnCours || !appels.length || !navigator.onLine) return;
    this.envoiEnCours = true;
    from(appels).pipe(
      concatMap((appel) => this.transmettre(appel).pipe(
        catchError((e: Error) => {
          // Toujours pas de connexion, ou session à rouvrir : on réessaiera.
          if (!estCoupure(e) && this.auth.sessionValue) this.garder({ ...appel, refus: e.message });
          return EMPTY;
        })
      ))
    ).subscribe({ complete: () => { this.envoiEnCours = false; this.change$.next(); } });
  }

  private transmettre(appel: AppelLocal, remplacer = false): Observable<ResultatAppelDto> {
    const { classeId, creneauId, date, demiJournee } = appel.cours;
    return this.service.enregistrer({ classeId, creneauId, date, demiJournee, marques: appel.marques, version: appel.version, saisiLe: appel.saisiLe, remplacer }).pipe(
      tap((r) => {
        // Une correction faite pendant l'envoi ne disparaît pas avec lui.
        if (this.local(appel.cours)?.saisiLe === appel.saisiLe) {
          if (r.conflit) this.garder({ ...appel, autre: r.appel });
          else this.oublier(appel);
        }
        if (!r.conflit) this.noter(appel.cours, r.appel);
        this.change$.next();
      })
    );
  }

  /** La copie de l'appareil connaît l'appel qui vient de partir. */
  private noter(cours: CoursAppelDto, fait: AppelFaitDto): void {
    for (const cle of ['semaine', `jour.${cours.classeId}.${cours.date}`]) {
      const copie = this.lire<AppelsDto>(cle);
      if (copie) this.ecrire(cle, { ...copie, cours: copie.cours.map((c) => (cleAppel(c) === cleAppel(cours) ? { ...c, appel: fait } : c)) });
    }
  }

  private garder(appel: AppelLocal): void {
    this.ecrire(`appel.${cleAppel(appel.cours)}`, appel);
  }

  /** Les listes d'élèves d'autres jours ne restent pas ; un appel pas encore parti, si. */
  private oublierAnciens(): void {
    this.cles('jour.').filter((c) => c.slice(-10) < aujourdhui()).forEach((c) => localStorage.removeItem(this.cle(c)));
  }

  private cle(nom: string): string {
    return `doniso.ecole.appels.${this.auth.sessionValue?.userId}.${nom}`;
  }

  private cles(prefixe: string): string[] {
    const debut = this.cle('');
    return Object.keys(localStorage).filter((c) => c.startsWith(debut + prefixe)).map((c) => c.slice(debut.length));
  }

  private lire<T>(nom: string): T | null {
    const texte = localStorage.getItem(this.cle(nom));
    return texte ? (JSON.parse(texte) as T) : null;
  }

  private ecrire(nom: string, valeur: unknown): void {
    localStorage.setItem(this.cle(nom), JSON.stringify(valeur));
  }
}
