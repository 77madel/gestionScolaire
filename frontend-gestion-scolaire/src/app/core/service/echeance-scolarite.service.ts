import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { EcheanceScolariteDto } from '../models/api/echeance-scolarite.model';

@Injectable({ providedIn: 'root' })
export class EcheanceScolariteService {
  private readonly base = `${environment.apiUrl}/echeances-scolarite`;

  constructor(private http: HttpClient) {}

  findByAnneeScolaire(anneeScolaireId: string): Observable<EcheanceScolariteDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<EcheanceScolariteDto[]>(this.base, { params });
  }

  create(dto: Omit<EcheanceScolariteDto, 'id' | 'niveauLibelle' | 'classeNom'>): Observable<EcheanceScolariteDto> {
    return this.http.post<EcheanceScolariteDto>(this.base, dto);
  }

  update(id: string, dto: Omit<EcheanceScolariteDto, 'id' | 'niveauLibelle' | 'classeNom'>): Observable<EcheanceScolariteDto> {
    return this.http.put<EcheanceScolariteDto>(`${this.base}/${id}`, dto);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
