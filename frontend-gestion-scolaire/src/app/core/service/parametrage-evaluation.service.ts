import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ParametrageEvaluationDto } from '../models/api/parametrage-evaluation.model';

/** Barème/coefficient par défaut d'un type d'évaluation, paramétrés par niveau/matière - cf. NOT-02. */
@Injectable({ providedIn: 'root' })
export class ParametrageEvaluationService {
  private readonly base = `${environment.apiUrl}/parametrage-evaluation`;

  constructor(private http: HttpClient) {}

  findByNiveauEtMatiere(niveauId: string, matiereId: string): Observable<ParametrageEvaluationDto[]> {
    const params = new HttpParams().set('niveauId', niveauId).set('matiereId', matiereId);
    return this.http.get<ParametrageEvaluationDto[]>(this.base, { params });
  }

  create(payload: Omit<ParametrageEvaluationDto, 'id'>): Observable<ParametrageEvaluationDto> {
    return this.http.post<ParametrageEvaluationDto>(this.base, payload);
  }

  update(id: string, payload: Omit<ParametrageEvaluationDto, 'id'>): Observable<ParametrageEvaluationDto> {
    return this.http.put<ParametrageEvaluationDto>(`${this.base}/${id}`, payload);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
