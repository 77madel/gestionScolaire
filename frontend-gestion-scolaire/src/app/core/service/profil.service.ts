import { Injectable, computed, signal } from '@angular/core';
import { Observable, catchError, distinctUntilChanged, map, of, shareReplay, tap } from 'rxjs';
import { AuthService } from './auth.service';
import { EtablissementService } from './etablissement.service';
import { estCoupure } from '../utils/coupure.util';
import { EXEMPLES_PAR_DEFAUT, EXEMPLES_PAR_PROFIL, ExemplesSaisie } from '../libelles/exemples-saisie';
import { LIBELLES_ROLE } from '../libelles/roles';
import { Role } from '../models/api/enums';
import { CleLibelle, LIBELLES_PAR_DEFAUT, Module, ProfilEtablissementDto } from '../models/api/profil.model';

/**
 * Profil de l'établissement connecté (cycles, modules actifs, libellés), chargé une fois par
 * session et oublié à chaque changement de compte. Un compte sans établissement (SUPER_ADMIN)
 * ou une erreur réseau donne un profil absent : aucun module n'est alors considéré actif.
 */
@Injectable({ providedIn: 'root' })
export class ProfilService {
  private readonly profilCourant = signal<ProfilEtablissementDto | null>(null);
  private chargement$: Observable<ProfilEtablissementDto | null> | null = null;

  /** Profil chargé, ou null tant qu'il ne l'est pas. */
  readonly profil = this.profilCourant.asReadonly();

  readonly libelles = computed<Record<CleLibelle, string>>(() => ({
    ...LIBELLES_PAR_DEFAUT,
    ...(this.profilCourant()?.libelles ?? {}),
  }));

  /** Exemples de saisie (placeholders) du profil, scolaires par défaut. */
  readonly exemples = computed<ExemplesSaisie>(() => {
    const profil = this.profilCourant()?.profil;
    return profil ? EXEMPLES_PAR_PROFIL[profil] : EXEMPLES_PAR_DEFAUT;
  });

  constructor(
    private readonly etablissementService: EtablissementService,
    private readonly authService: AuthService
  ) {
    authService.session$
      .pipe(
        map((session) => session?.userId ?? null),
        distinctUntilChanged()
      )
      .subscribe(() => this.reinitialiser());
  }

  /** Charge le profil (une seule requête par session, partagée entre les appelants). */
  charger(): Observable<ProfilEtablissementDto | null> {
    if (!this.chargement$) {
      this.chargement$ = this.etablissementService.profil().pipe(
        tap((profil) => localStorage.setItem(this.cleCopie, JSON.stringify(profil))),
        catchError((e) => of(this.copie(e))),
        tap((profil) => this.profilCourant.set(profil)),
        shareReplay(1)
      );
    }
    return this.chargement$;
  }

  /** Sans connexion, le dernier profil lu par ce compte : sinon, aucun écran ne s'ouvrirait. */
  private copie(erreur: unknown): ProfilEtablissementDto | null {
    const texte = estCoupure(erreur) ? localStorage.getItem(this.cleCopie) : null;
    return texte ? (JSON.parse(texte) as ProfilEtablissementDto) : null;
  }

  private get cleCopie(): string {
    return `doniso.profil.${this.authService.sessionValue?.userId}`;
  }

  moduleActif$(module: Module): Observable<boolean> {
    return this.charger().pipe(map((profil) => !!profil?.modulesActifs?.includes(module)));
  }

  /** Lecture synchrone : false tant que le profil n'est pas chargé. */
  moduleActif(module: Module): boolean {
    return !!this.profilCourant()?.modulesActifs?.includes(module);
  }

  libelle(cle: CleLibelle): string {
    return this.libelles()[cle];
  }

  /** Nom d'un rôle dans cet établissement : le rôle ELEVE et le rôle PARENT n'ont pas le même nom dans une université. */
  nomRole(role: Role): string {
    if (role === Role.ELEVE) return this.libelle('eleve').replace(/^./, (lettre) => lettre.toUpperCase());
    return role === Role.PARENT && this.moduleActif('LMD') ? 'Garant' : LIBELLES_ROLE[role] ?? role;
  }

  /** Rôle du compte connecté, avec le nom que la direction lui a donné s'il en a un. */
  nomDeMonRole(): string {
    const session = this.authService.sessionValue;
    return session?.nomRole ?? (session ? this.nomRole(session.role) : '');
  }

  reinitialiser(): void {
    this.chargement$ = null;
    this.profilCourant.set(null);
  }
}
