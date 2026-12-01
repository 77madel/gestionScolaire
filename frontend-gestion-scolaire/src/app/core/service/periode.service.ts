import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PeriodeDto } from '../models/api/periode.model';

@Injectable({ providedIn: 'root' })
export class PeriodeService {
  private readonly base = `${environment.apiUrl}/periodes`;

  constructor(private http: HttpClient) {}

  findByAnneeScolaire(anneeScolaireId: string): Observable<PeriodeDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<PeriodeDto[]>(this.base, { params });
  }

  findById(id: string): Observable<PeriodeDto> {
    return this.http.get<PeriodeDto>(`${this.base}/${id}`);
  }

  saisieOuverte(id: string): Observable<boolean> {
    return this.http.get<boolean>(`${this.base}/${id}/saisie-ouverte`);
  }

  /** Marque cette période comme "finale" (l'ancienne période finale de l'année est démarquée automatiquement). */
  marquerFinale(id: string): Observable<PeriodeDto> {
    return this.http.post<PeriodeDto>(`${this.base}/${id}/marquer-finale`, {});
  }
}
