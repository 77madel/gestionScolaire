import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { NoteDto } from '../models/api/note.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class NoteService {
  private readonly base = `${environment.apiUrl}/notes`;

  constructor(private http: HttpClient) {}

  findByEvaluation(evaluationId: string): Observable<NoteDto[]> {
    return this.http.get<NoteDto[]>(`${this.base}/evaluation/${evaluationId}`);
  }

  findByEleve(eleveId: string, options?: { page?: number; size?: number }): Observable<Page<NoteDto>> {
    const params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    return this.http.get<Page<NoteDto>>(`${this.base}/eleve/${eleveId}`, { params });
  }

  moyenneMatiere(eleveId: string, matiereId: string, periodeId: string): Observable<number> {
    const params = new HttpParams().set('eleveId', eleveId).set('matiereId', matiereId).set('periodeId', periodeId);
    return this.http.get<number>(`${this.base}/moyenne-matiere`, { params });
  }

  saisir(evaluationId: string, eleveId: string, valeur: number, saisiParId: string): Observable<NoteDto> {
    return this.http.post<NoteDto>(this.base, { evaluationId, eleveId, valeur, saisiParId });
  }

  update(id: string, evaluationId: string, eleveId: string, valeur: number, saisiParId: string): Observable<NoteDto> {
    return this.http.put<NoteDto>(`${this.base}/${id}`, { evaluationId, eleveId, valeur, saisiParId });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
