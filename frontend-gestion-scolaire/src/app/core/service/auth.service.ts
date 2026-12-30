import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, tap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  DemandeReinitialisationRequest,
  LoginRequest,
  LoginResponse,
  RefreshRequest,
  ReinitialisationMotDePasseRequest,
  ReponseCodeSms,
  SessionUtilisateur,
} from '../models/api/auth.model';

const CLE_STOCKAGE = 'gs_session';

/**
 * Authentification réelle contre l'API Spring Boot (JWT + refresh token).
 * La session (token, refreshToken, identité) est conservée dans le localStorage
 * pour survivre à un rechargement de page.
 */
@Injectable({
  providedIn: 'root',
})
export class AuthService {
  private sessionSubject: BehaviorSubject<SessionUtilisateur | null>;
  public session$: Observable<SessionUtilisateur | null>;

  constructor(private http: HttpClient) {
    this.sessionSubject = new BehaviorSubject<SessionUtilisateur | null>(this.lireSessionStockee());
    this.session$ = this.sessionSubject.asObservable();
  }

  private lireSessionStockee(): SessionUtilisateur | null {
    const brut = localStorage.getItem(CLE_STOCKAGE);
    return brut ? (JSON.parse(brut) as SessionUtilisateur) : null;
  }

  public get sessionValue(): SessionUtilisateur | null {
    return this.sessionSubject.value;
  }

  public get token(): string | null {
    return this.sessionSubject.value?.token ?? null;
  }

  public get estConnecte(): boolean {
    return !!this.sessionSubject.value?.token;
  }

  login(login: string, motDePasse: string, code?: string): Observable<LoginResponse> {
    const requete: LoginRequest = { login, motDePasse, code };
    return this.http.post<LoginResponse>(`${environment.apiUrl}/auth/login`, requete).pipe(
      tap((reponse) => this.enregistrerSession(reponse))
    );
  }

  /** Vrai si l'envoi de SMS est branché : sinon, la connexion d'un parent par téléphone n'est pas proposée. */
  codeParSmsActif(): Observable<{ actif: boolean }> {
    return this.http.get<{ actif: boolean }>(`${environment.apiUrl}/auth/code`);
  }

  demanderCodeParSms(telephone: string): Observable<void> {
    return this.http.post<void>(`${environment.apiUrl}/auth/code`, { telephone });
  }

  /** Ouvre la session, ou renvoie les comptes entre lesquels choisir quand le numéro en ouvre plusieurs. */
  connecterAvecCode(telephone: string, code: string, compte?: string): Observable<ReponseCodeSms> {
    return this.http.post<ReponseCodeSms>(`${environment.apiUrl}/auth/connexion-code`, { telephone, code, compte }).pipe(
      tap((reponse) => reponse.session && this.enregistrerSession(reponse.session))
    );
  }

  /** Échange le refresh token contre un nouveau jeton d'accès (rotation côté backend). */
  refresh(): Observable<LoginResponse> {
    const refreshToken = this.sessionSubject.value?.refreshToken;
    if (!refreshToken) {
      // Erreur renvoyée via l'Observable (pas de "throw" synchrone) pour que
      // catchError()/interceptors en aval puissent la traiter normalement.
      return throwError(() => new Error('Aucun refresh token disponible.'));
    }
    const requete: RefreshRequest = { refreshToken };
    return this.http.post<LoginResponse>(`${environment.apiUrl}/auth/refresh`, requete).pipe(
      tap((reponse) => this.enregistrerSession(reponse))
    );
  }

  logout(): void {
    const refreshToken = this.sessionSubject.value?.refreshToken;
    localStorage.removeItem(CLE_STOCKAGE);
    this.sessionSubject.next(null);
    if (refreshToken) {
      // Révocation best-effort : on ne bloque pas la déconnexion locale si ça échoue.
      this.http.post(`${environment.apiUrl}/auth/logout`, { refreshToken } as RefreshRequest).subscribe({
        error: () => {},
      });
    }
  }

  /** Toujours un succès côté API, qu'un compte corresponde ou non à l'identifiant - cf. AuthController. */
  demanderReinitialisation(identifiant: string): Observable<void> {
    const requete: DemandeReinitialisationRequest = { identifiant };
    return this.http.post<void>(`${environment.apiUrl}/auth/mot-de-passe-oublie`, requete);
  }

  reinitialiserMotDePasse(token: string, nouveauMotDePasse: string): Observable<void> {
    const requete: ReinitialisationMotDePasseRequest = { token, nouveauMotDePasse };
    return this.http.post<void>(`${environment.apiUrl}/auth/reinitialiser-mot-de-passe`, requete);
  }

  private enregistrerSession(reponse: LoginResponse): void {
    const session: SessionUtilisateur = {
      token: reponse.token,
      refreshToken: reponse.refreshToken,
      userId: reponse.userId,
      login: reponse.login,
      role: reponse.role,
      nomRole: reponse.nomRole,
    };
    localStorage.setItem(CLE_STOCKAGE, JSON.stringify(session));
    this.sessionSubject.next(session);
  }
}
