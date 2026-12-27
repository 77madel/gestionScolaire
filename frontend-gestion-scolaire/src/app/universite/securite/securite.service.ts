import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { FiltreJournal, JournalDto, ReglageSecuriteDto, SecuriteDto, SessionDto } from './securite.model';

/** API de la sécurité et du journal, réservée à la direction. */
@Injectable({ providedIn: 'root' })
export class SecuriteService {
  private readonly base = `${environment.apiUrl}/universite/securite`;

  constructor(private http: HttpClient) {}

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
