import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { EvaluationDto } from '../models/api/evaluation.model';

@Injectable({ providedIn: 'root' })
export class EvaluationService {
  private readonly base = `${environment.apiUrl}/evaluations`;

  constructor(private http: HttpClient) {}

  findByClasseEtPeriode(classeId: string, periodeId: string): Observable<EvaluationDto[]> {
    const params = new HttpParams().set('classeId', classeId).set('periodeId', periodeId);
    return this.http.get<EvaluationDto[]>(this.base, { params });
  }

  findById(id: string): Observable<EvaluationDto> {
    return this.http.get<EvaluationDto>(`${this.base}/${id}`);
  }

  create(evaluation: Omit<EvaluationDto, 'id'>): Observable<EvaluationDto> {
    return this.http.post<EvaluationDto>(this.base, evaluation);
  }

  update(id: string, evaluation: Omit<EvaluationDto, 'id'>): Observable<EvaluationDto> {
    return this.http.put<EvaluationDto>(`${this.base}/${id}`, evaluation);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  /** Dérogation exceptionnelle de date limite de saisie, réservée à la direction - cf. NOT-05. */
  accorderDerogation(id: string, nouvelleDateLimite: string, utilisateurId: string, motif?: string): Observable<EvaluationDto> {
    let params = new HttpParams().set('nouvelleDateLimite', nouvelleDateLimite).set('utilisateurId', utilisateurId);
    if (motif) params = params.set('motif', motif);
    return this.http.post<EvaluationDto>(`${this.base}/${id}/deroger`, {}, { params });
  }
}
