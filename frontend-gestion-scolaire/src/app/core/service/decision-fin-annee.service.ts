import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DecisionFinAnneeDto } from '../models/api/decision-fin-annee.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class DecisionFinAnneeService {
  private readonly base = `${environment.apiUrl}/decisions-fin-annee`;

  constructor(private http: HttpClient) {}

  findEnAttente(anneeScolaireId: string, options?: { page?: number; size?: number }): Observable<Page<DecisionFinAnneeDto>> {
    const params = new HttpParams()
      .set('anneeScolaireId', anneeScolaireId)
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    return this.http.get<Page<DecisionFinAnneeDto>>(`${this.base}/en-attente`, { params });
  }

  findById(id: string): Observable<DecisionFinAnneeDto> {
    return this.http.get<DecisionFinAnneeDto>(`${this.base}/${id}`);
  }

  /** Suggestion automatique (statut EN_ATTENTE) ; ne change rien à la scolarité de l'élève. */
  proposer(eleveId: string, anneeScolaireId: string): Observable<DecisionFinAnneeDto> {
    const params = new HttpParams().set('eleveId', eleveId).set('anneeScolaireId', anneeScolaireId);
    return this.http.post<DecisionFinAnneeDto>(`${this.base}/proposer`, {}, { params });
  }

  /** Campagne de réinscription (INS-04) : élèves validés (passage/redoublement) sans inscription pour cette année. */
  findAReinscrire(anneeScolaireActiveId: string): Observable<DecisionFinAnneeDto[]> {
    const params = new HttpParams().set('anneeScolaireActiveId', anneeScolaireActiveId);
    return this.http.get<DecisionFinAnneeDto[]>(`${this.base}/a-reinscrire`, { params });
  }
}
