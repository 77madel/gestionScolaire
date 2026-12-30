import { HttpClient } from '@angular/common/http';
import { Injectable, signal } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { Observable, catchError, distinctUntilChanged, map, of, shareReplay, switchMap, tap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Role } from '../models/api/enums';
import { AuthService } from '../service/auth.service';
import { ProfilService } from '../service/profil.service';
import { estCoupure } from '../utils/coupure.util';
import { DroitEcole, DroitPersonneSaisieDto, DroitsEcoleDto, Exigence, RoleCreeSaisieDto } from './droits-ecole.model';

const FRAICHEUR_MS = 60_000;

/** Rôles dont la direction règle les droits ; l'enseignant garde son espace, plus ce qu'on lui ouvre. */
export const ROLES_REGLABLES = [Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE, Role.SURVEILLANCE, Role.ECONOME];

/** Ce que l'enseignant fait déjà dans ses propres classes, sur des écrans partagés avec le personnel. */
const PROPRES_A_L_ENSEIGNANT: Exigence[] = ['NOTES_VOIR', 'NOTES_GERER', 'ABSENCES_VOIR', 'ABSENCES_GERER'];

/**
 * Droits du compte connecté dans une école, pour ne montrer que ce qui lui est ouvert : le serveur contrôle les mêmes
 * à chaque requête. Relus au plus une fois par minute en changeant de page. Une université a ses propres droits
 * (universite/droits) : ici, rien n'y est masqué.
 */
@Injectable({ providedIn: 'root' })
export class DroitsEcoleService {
  private readonly base = `${environment.apiUrl}/droits`;
  private readonly droits = signal<ReadonlySet<DroitEcole> | null>(null);
  readonly lus$ = toObservable(this.droits);
  private chargement$: Observable<void> | null = null;
  private lusLe = 0;

  constructor(private http: HttpClient, private auth: AuthService, private profil: ProfilService) {
    auth.session$.pipe(map((s) => s?.userId ?? null), distinctUntilChanged()).subscribe(() => {
      this.chargement$ = null;
      this.lusLe = 0;
      this.droits.set(null);
    });
  }

  peut(exigence: Exigence): boolean {
    const role = this.auth.sessionValue?.role;
    if (role === Role.ADMINISTRATEUR || this.profil.moduleActif('LMD')) return true;
    return this.ouvert(exigence) || (role === Role.ENSEIGNANT && PROPRES_A_L_ENSEIGNANT.includes(exigence));
  }

  /** Ouvert par un droit réglable, sans compter ce que le rôle fait de lui-même. */
  ouvert(exigence: Exigence): boolean {
    return exigence !== 'DIRECTION' && !!this.droits()?.has(exigence);
  }

  /** Attend la première lecture ; ensuite, répond tout de suite et relit en arrière-plan. */
  charger(): Observable<void> {
    const role = this.auth.sessionValue?.role;
    if (!role || ![...ROLES_REGLABLES, Role.ENSEIGNANT].includes(role)) return of(undefined);
    if (!this.chargement$ || Date.now() - this.lusLe > FRAICHEUR_MS) {
      this.lusLe = Date.now();
      this.chargement$ = this.profil.charger().pipe(
        switchMap(() => (this.profil.moduleActif('LMD') ? of([]) : this.http.get<DroitEcole[]>(`${this.base}/moi`).pipe(
          tap((droits) => localStorage.setItem(this.cleCopie, JSON.stringify(droits))), catchError((e) => this.copie(e))))),
        tap((droits) => this.droits.set(new Set(droits))),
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

  /** Sans connexion, les derniers droits lus par ce compte : sinon, la caisse et les inscriptions ne s'ouvriraient pas. */
  private copie(erreur: unknown): Observable<DroitEcole[]> {
    const texte = estCoupure(erreur) ? localStorage.getItem(this.cleCopie) : null;
    return texte ? of(JSON.parse(texte) as DroitEcole[]) : throwError(() => erreur);
  }

  private get cleCopie(): string {
    return `doniso.droits.${this.auth.sessionValue?.userId}`;
  }

  // --- Réglage par la direction ---

  vue(): Observable<DroitsEcoleDto> {
    return this.http.get<DroitsEcoleDto>(this.base);
  }

  regler(role: Role, droits: DroitEcole[]): Observable<DroitsEcoleDto> {
    return this.http.put<DroitsEcoleDto>(`${this.base}/roles/${role}`, { droits });
  }

  retablir(role: Role): Observable<DroitsEcoleDto> {
    return this.http.delete<DroitsEcoleDto>(`${this.base}/roles/${role}`);
  }

  /** id null : crée un rôle propre à l'école. */
  enregistrerRole(id: string | null, saisie: RoleCreeSaisieDto): Observable<DroitsEcoleDto> {
    return id ? this.http.put<DroitsEcoleDto>(`${this.base}/roles-crees/${id}`, saisie) : this.http.post<DroitsEcoleDto>(`${this.base}/roles-crees`, saisie);
  }

  supprimerRole(id: string): Observable<DroitsEcoleDto> {
    return this.http.delete<DroitsEcoleDto>(`${this.base}/roles-crees/${id}`);
  }

  ajouterRoles(id: string, roles: Role[], crees: string[]): Observable<DroitsEcoleDto> {
    return this.http.put<DroitsEcoleDto>(`${this.base}/personnes/${id}/roles`, { roles, crees });
  }

  excepter(id: string, saisie: DroitPersonneSaisieDto): Observable<DroitsEcoleDto> {
    return this.http.post<DroitsEcoleDto>(`${this.base}/personnes/${id}`, saisie);
  }

  retirer(id: string, droit: DroitEcole): Observable<DroitsEcoleDto> {
    return this.http.delete<DroitsEcoleDto>(`${this.base}/personnes/${id}/${droit}`);
  }
}
