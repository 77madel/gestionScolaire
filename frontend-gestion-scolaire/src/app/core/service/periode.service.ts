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

  /** Paramétrage des périodes de l'établissement : deux périodes peuvent-elles se chevaucher ? */
  getParametrage(): Observable<{ chevauchementAutorise: boolean }> {
    return this.http.get<{ chevauchementAutorise: boolean }>(`${this.base}/parametrage`);
  }

  modifierParametrage(parametrage: { chevauchementAutorise: boolean }): Observable<{ chevauchementAutorise: boolean }> {
    return this.http.put<{ chevauchementAutorise: boolean }>(`${this.base}/parametrage`, parametrage);
  }

  findById(id: string): Observable<PeriodeDto> {
    return this.http.get<PeriodeDto>(`${this.base}/${id}`);
  }

  create(periode: Omit<PeriodeDto, 'id'>): Observable<PeriodeDto> {
    return this.http.post<PeriodeDto>(this.base, periode);
  }

  update(id: string, periode: Omit<PeriodeDto, 'id'>): Observable<PeriodeDto> {
    return this.http.put<PeriodeDto>(`${this.base}/${id}`, periode);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  saisieOuverte(id: string): Observable<boolean> {
    return this.http.get<boolean>(`${this.base}/${id}/saisie-ouverte`);
  }

  /** Marque cette période comme "finale" (l'ancienne période finale de l'année est démarquée automatiquement). */
  marquerFinale(id: string): Observable<PeriodeDto> {
    return this.http.post<PeriodeDto>(`${this.base}/${id}/marquer-finale`, {});
  }
}
