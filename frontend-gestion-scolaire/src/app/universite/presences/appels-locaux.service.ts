import { Injectable } from '@angular/core';
import { EMPTY, Observable, catchError, concatMap, from, map, of, tap, throwError } from 'rxjs';
import { AuthService, Role } from '@core';
import { estCoupure } from '../../core/utils/coupure.util';
import { aujourdHui, decaler } from '../bornes-dates';
import { AppelLocal, AppelSaisieDto, FeuilleAppelDto, SeanceAppelDto } from './presences.model';
import { PresencesService } from './presences.service';

const NOUVEL_ESSAI_MS = 30_000;

/** Heure locale sans fuseau, comme celles du serveur : 2027-01-04T08:00:00. */
export function maintenant(): string {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60_000).toISOString().slice(0, 19);
}

/**
 * Garde l'appel sur l'appareil quand la connexion tombe, puis l'envoie dès qu'elle revient (EF-PRE-03). Le serveur
 * reconnaît un appel déjà reçu : le renvoyer ne crée pas de doublon. Rien n'est partagé d'un compte à l'autre.
 */
@Injectable({ providedIn: 'root' })
export class AppelsLocauxService {
  private envoiEnCours = false;

  constructor(private service: PresencesService, private auth: AuthService) {
    window.addEventListener('online', () => this.envoyer());
    setInterval(() => this.envoyer(), NOUVEL_ESSAI_MS);
  }

  // --- Lecture, avec la dernière copie si la connexion manque ---

  /** Les séances d'aujourd'hui de l'enseignant sont gardées avec leurs listes, pour faire l'appel même si la connexion tombe ensuite. */
  seances(jour: string): Observable<SeanceAppelDto[]> {
    const cle = `jour.${jour}`;
    return this.service.seances(jour).pipe(
      tap((seances) => {
        this.oublierAnciennes();
        if (jour !== aujourdHui() || this.auth.sessionValue?.role !== Role.ENSEIGNANT) return;
        this.ecrire(cle, seances);
        from(seances).pipe(concatMap((s) => this.feuille(s.seance.id).pipe(catchError(() => EMPTY)))).subscribe();
      }),
      catchError((e) => this.copie<SeanceAppelDto[]>(cle, e))
    );
  }

  feuille(seanceId: string): Observable<FeuilleAppelDto> {
    const cle = `feuille.${seanceId}`;
    return this.service.feuille(seanceId).pipe(tap((f) => this.ecrire(cle, f)), catchError((e) => this.copie<FeuilleAppelDto>(cle, e)));
  }

  // --- Saisie ---

  local(seanceId: string): AppelLocal | null {
    return this.lire<AppelLocal>(`appel.${seanceId}`);
  }

  /** Appels terminés que le serveur n'a pas encore reçus. */
  get enAttente(): AppelLocal[] {
    return this.cles('appel.').map((cle) => this.lire<AppelLocal>(cle)).filter((a): a is AppelLocal => !!a?.aEnvoyer)
      .sort((a, b) => a.debut.localeCompare(b.debut));
  }

  /** Garde une saisie en cours : fermer la page ne la perd pas. */
  garder(feuille: FeuilleAppelDto, saisie: AppelSaisieDto, aEnvoyer = false): AppelLocal {
    const appel: AppelLocal = {
      seanceId: feuille.seance.id, cours: feuille.seance.ecIntitule, debut: feuille.seance.debut, limite: feuille.limite,
      saisie, saisiLe: maintenant(), aEnvoyer, refus: null,
    };
    this.ecrire(`appel.${appel.seanceId}`, appel);
    return appel;
  }

  oublier(seanceId: string): void {
    localStorage.removeItem(this.cle(`appel.${seanceId}`));
  }

  /** Rend la feuille enregistrée, ou null si l'appel est gardé ici en attendant la connexion. */
  enregistrer(feuille: FeuilleAppelDto, saisie: AppelSaisieDto): Observable<FeuilleAppelDto | null> {
    const appel = this.garder(feuille, saisie, true);
    return this.transmettre(appel).pipe(
      catchError((e) => {
        if (estCoupure(e)) return of(null);
        this.garder(feuille, saisie);
        return throwError(() => e);
      })
    );
  }

  /** Envoie ce qui attend, l'un après l'autre. Un appel refusé reste ici, avec la raison, jusqu'à ce que quelqu'un décide. */
  envoyer(): void {
    const appels = this.auth.sessionValue ? this.enAttente.filter((a) => !a.refus) : [];
    if (this.envoiEnCours || !appels.length || !navigator.onLine) return;
    this.envoiEnCours = true;
    from(appels).pipe(
      concatMap((appel) => this.transmettre(appel, true).pipe(
        catchError((e: Error) => {
          // Toujours pas de connexion, ou session à rouvrir : on réessaiera.
          if (!estCoupure(e) && this.auth.sessionValue) this.ecrire(`appel.${appel.seanceId}`, { ...appel, refus: e.message });
          return EMPTY;
        })
      ))
    ).subscribe({ complete: () => (this.envoiEnCours = false) });
  }

  /** apresCoupure : l'heure de saisie accompagne l'appel, pour que le serveur l'accepte même si le cours est terminé. */
  private transmettre(appel: AppelLocal, apresCoupure = false): Observable<FeuilleAppelDto> {
    return this.service.enregistrer(appel.seanceId, { ...appel.saisie, motif: this.motif(appel), ...(apresCoupure && maintenant() > appel.limite ? { saisiLe: appel.saisiLe } : {}) }).pipe(
      tap((f) => {
        this.ecrire(`feuille.${appel.seanceId}`, f);
        // Une correction faite pendant l'envoi ne disparaît pas avec lui.
        if (this.local(appel.seanceId)?.saisiLe === appel.saisiLe) this.oublier(appel.seanceId);
      })
    );
  }

  /** Fait à temps mais transmis après la limite : le serveur demande un motif, le voici. */
  private motif(appel: AppelLocal): string | null {
    if (appel.saisie.motif || appel.saisiLe > appel.limite || maintenant() <= appel.limite) return appel.saisie.motif;
    const [jour, heure] = appel.saisiLe.split('T');
    return `Appel saisi sans connexion le ${jour.split('-').reverse().join('/')} à ${heure.slice(0, 5)}, transmis ensuite.`;
  }

  // --- Stockage de l'appareil ---

  private copie<T>(cle: string, erreur: Error): Observable<T> {
    const copie = estCoupure(erreur) ? this.lire<T>(cle) : null;
    if (copie) return of(copie);
    return throwError(() => (estCoupure(erreur) ? new Error('Pas de connexion, et cette page n’a pas été gardée sur cet appareil.') : erreur));
  }

  /** Les listes d'étudiants ne restent pas sur l'appareil après le lendemain, ni les brouillons après un mois. */
  private oublierAnciennes(): void {
    const hier = decaler(aujourdHui(), { jours: -1 });
    this.cles('jour.').filter((cle) => cle.slice(5) < hier).forEach((cle) => localStorage.removeItem(this.cle(cle)));
    this.cles('feuille.').filter((cle) => (this.lire<FeuilleAppelDto>(cle)?.seance.debut ?? '') < hier).forEach((cle) => localStorage.removeItem(this.cle(cle)));
    this.cles('appel.').map((cle) => this.lire<AppelLocal>(cle)).filter((a) => a && !a.aEnvoyer && a.saisiLe < decaler(aujourdHui(), { mois: -1 }))
      .forEach((a) => this.oublier(a!.seanceId));
  }

  private cle(nom: string): string {
    return `doniso.appels.${this.auth.sessionValue?.userId}.${nom}`;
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
