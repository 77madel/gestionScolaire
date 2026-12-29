import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { LIBELLES_ROLE } from '../../core/libelles/roles';
import { Role } from '../../core/models/api/enums';
import { ProfilService } from '../../core/service/profil.service';
import { environment } from '../../../environments/environment';
import { FiltreJournal, JournalDto, ReglageSecuriteDto, SecuriteDto, SessionDto, lisible, nomRole } from './securite.model';

/** API de la sécurité et du journal, réservée à la direction de l'établissement. */
@Injectable({ providedIn: 'root' })
export class SecuriteService {
  private readonly base = `${environment.apiUrl}/securite`;
  /** Les mêmes écrans servent aux écoles, avec leurs mots et leurs adresses. */
  get ecole(): boolean {
    return !this.profil.moduleActif('LMD');
  }

  get racine(): string {
    return this.ecole ? '/ecole' : '/universite';
  }

  nomRole(role: Role): string {
    return this.ecole ? LIBELLES_ROLE[role] : nomRole(role);
  }

  lisible(code: string): string {
    return lisible(code, this.ecole);
  }

  constructor(private http: HttpClient, private profil: ProfilService) {}

  vue(): Observable<SecuriteDto> {
    return this.http.get<SecuriteDto>(this.base);
  }

  regler(reglage: ReglageSecuriteDto): Observable<SecuriteDto> {
    return this.http.put<SecuriteDto>(`${this.base}/reglage`, reglage);
  }

  reinitialiser(utilisateurId: string): Observable<SecuriteDto> {
    return this.http.delete<SecuriteDto>(`${this.base}/doubles/${utilisateurId}`);
  }

  sessions(): Observable<SessionDto[]> {
    return this.http.get<SessionDto[]>(`${this.base}/sessions`);
  }

  fermer(utilisateurId: string): Observable<SessionDto[]> {
    return this.http.delete<SessionDto[]>(`${this.base}/sessions/${utilisateurId}`);
  }

  actions(): Observable<string[]> {
    return this.http.get<string[]>(`${this.base}/journal/actions`);
  }

  journal(filtre: FiltreJournal, page: number): Observable<JournalDto> {
    return this.http.get<JournalDto>(`${this.base}/journal`, { params: { ...filtre, page } });
  }

  exporter(filtre: FiltreJournal): Observable<Blob> {
    return this.http.get(`${this.base}/journal/export`, { params: { ...filtre }, responseType: 'blob' });
  }
}
