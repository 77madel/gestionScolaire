import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { JournalAuditDto, JournalAuditFiltresPlateforme } from '../models/api/journal-audit.model';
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

  /** Vue plateforme (SUPER_ADMIN) : tous établissements, filtrable - cf. SecurityConfig. */
  listerPlateforme(
    filtres: JournalAuditFiltresPlateforme,
    options: { page: number; size: number },
  ): Observable<Page<JournalAuditDto>> {
    let params = new HttpParams().set('page', options.page).set('size', options.size);
    Object.entries(filtres).forEach(([cle, valeur]) => {
      if (valeur !== undefined && valeur !== null && valeur !== '') {
        params = params.set(cle, valeur);
      }
    });
    return this.http.get<Page<JournalAuditDto>>(`${this.base}/plateforme`, { params });
  }
}
