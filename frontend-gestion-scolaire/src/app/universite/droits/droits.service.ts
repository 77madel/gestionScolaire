import { HttpClient } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { Observable, catchError, distinctUntilChanged, map, of, shareReplay, tap } from 'rxjs';
import { AuthService } from '../../core/service/auth.service';
import { Role } from '../../core/models/api/enums';
import { environment } from '../../../environments/environment';
import { Droit, DroitTemporaireSaisieDto, DroitsDto, RoleSaisieDto } from './droits.model';

const FRAICHEUR_MS = 60_000;

/**
 * Droits du compte connecté, pour ne montrer que ce qui lui est ouvert : le serveur contrôle les mêmes à chaque
 * requête. Relus au plus une fois par minute en changeant de page, pour suivre un changement de la direction.
 */
@Injectable({ providedIn: 'root' })
export class DroitsService {
  private readonly base = `${environment.apiUrl}/universite`;
  private readonly droits = signal<ReadonlySet<Droit> | null>(null);
  /** Droits lus, ou null tant qu'ils ne le sont pas et pour la direction, qui les a tous. */
  readonly lus$ = toObservable(this.droits);
  private chargement$: Observable<void> | null = null;
  private lusLe = 0;

  constructor(private http: HttpClient, private auth: AuthService) {
    auth.session$.pipe(map((s) => s?.userId ?? null), distinctUntilChanged()).subscribe(() => {
      this.chargement$ = null;
      this.lusLe = 0;
      this.droits.set(null);
    });
  }

  peut(droit: Droit): boolean {
    return this.auth.sessionValue?.role === Role.ADMINISTRATEUR || !!this.droits()?.has(droit);
  }

  /** Attend la première lecture ; ensuite, répond tout de suite et relit en arrière-plan. */
  charger(): Observable<void> {
    const role = this.auth.sessionValue?.role;
    if (role !== Role.SECRETARIAT && role !== Role.RESPONSABLE_PEDAGOGIQUE) return of(undefined);
    if (!this.chargement$ || Date.now() - this.lusLe > FRAICHEUR_MS) {
      this.lusLe = Date.now();
      this.chargement$ = this.http.get<Droit[]>(`${this.base}/mes-droits`).pipe(
        tap((d) => this.droits.set(new Set(d))),
        map(() => undefined),
        catchError(() => {
          this.lusLe = 0;
          return of(undefined);
        }),
        shareReplay(1)
      );
      if (this.droits()) this.chargement$.subscribe();
    }
    return this.droits() ? of(undefined) : this.chargement$;
  }

  // --- Réglage par la direction ---

  vue(): Observable<DroitsDto> {
    return this.http.get<DroitsDto>(`${this.base}/securite/droits`);
  }

  enregistrer(role: RoleSaisieDto): Observable<DroitsDto> {
    return this.http.post<DroitsDto>(`${this.base}/securite/droits/roles`, role);
  }

  supprimer(roleId: string): Observable<DroitsDto> {
    return this.http.delete<DroitsDto>(`${this.base}/securite/droits/roles/${roleId}`);
  }

  attribuer(utilisateurId: string, roleId: string | null): Observable<DroitsDto> {
    return this.http.put<DroitsDto>(`${this.base}/securite/droits/comptes/${utilisateurId}`, { roleId });
  }

  donner(saisie: DroitTemporaireSaisieDto): Observable<DroitsDto> {
    return this.http.post<DroitsDto>(`${this.base}/securite/droits/temporaires`, saisie);
  }

  retirer(id: string): Observable<DroitsDto> {
    return this.http.delete<DroitsDto>(`${this.base}/securite/droits/temporaires/${id}`);
  }
}
