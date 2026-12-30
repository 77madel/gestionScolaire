import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ParentConnuDto, TuteurDto } from '../models/api/tuteur.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class TuteurService {
  private readonly base = `${environment.apiUrl}/tuteurs`;

  constructor(private http: HttpClient) {}

  /** Liste globale des tuteurs, tous élèves confondus, avec recherche optionnelle. */
  findAll(options?: { q?: string; page?: number; size?: number }): Observable<Page<TuteurDto>> {
    let params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    if (options?.q) params = params.set('q', options.q);
    return this.http.get<Page<TuteurDto>>(this.base, { params });
  }

  findByEleve(eleveId: string): Observable<TuteurDto[]> {
    return this.http.get<TuteurDto[]>(`${this.base}/eleve/${eleveId}`);
  }

  /** Enfant(s) du compte PARENT actuellement connecté - cf. COM-03. */
  moi(): Observable<TuteurDto[]> {
    return this.http.get<TuteurDto[]>(`${this.base}/moi`);
  }

  findContactPrincipal(eleveId: string): Observable<TuteurDto> {
    return this.http.get<TuteurDto>(`${this.base}/eleve/${eleveId}/principal`);
  }

  /** Parents déjà enregistrés dans l'école, par nom ou téléphone. */
  connus(q: string): Observable<ParentConnuDto[]> {
    return this.http.get<ParentConnuDto[]>(`${this.base}/connus`, { params: { q } });
  }

  create(tuteur: Partial<TuteurDto>): Observable<TuteurDto> {
    return this.http.post<TuteurDto>(this.base, tuteur);
  }

  update(id: string, tuteur: Partial<TuteurDto>): Observable<TuteurDto> {
    return this.http.put<TuteurDto>(`${this.base}/${id}`, tuteur);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
