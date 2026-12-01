import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { IncidentDisciplineDto } from '../models/api/incident-discipline.model';

@Injectable({ providedIn: 'root' })
export class IncidentDisciplineService {
  private readonly base = `${environment.apiUrl}/incidents-discipline`;

  constructor(private http: HttpClient) {}

  findByEleve(eleveId: string): Observable<IncidentDisciplineDto[]> {
    return this.http.get<IncidentDisciplineDto[]>(`${this.base}/eleve/${eleveId}`);
  }

  enregistrer(payload: { eleveId: string; periodeId: string; date: string; motif: string }): Observable<IncidentDisciplineDto> {
    return this.http.post<IncidentDisciplineDto>(this.base, payload);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
