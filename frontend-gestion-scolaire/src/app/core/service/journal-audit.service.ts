import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { JournalAuditDto } from '../models/api/journal-audit.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class JournalAuditService {
  private readonly base = `${environment.apiUrl}/journal-audit`;

  constructor(private http: HttpClient) {}

  /** Réservé à l'administration (cf. SecurityConfig). */
  findByEntite(entite: string, idEntite: string, options?: { size?: number }): Observable<Page<JournalAuditDto>> {
    const params = new HttpParams().set('size', options?.size ?? 20);
    return this.http.get<Page<JournalAuditDto>>(`${this.base}/entite/${entite}/${idEntite}`, { params });
  }
}
