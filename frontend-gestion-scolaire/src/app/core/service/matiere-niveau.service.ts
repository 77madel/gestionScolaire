import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MatiereNiveauDto } from '../models/api/matiere-niveau.model';

@Injectable({ providedIn: 'root' })
export class MatiereNiveauService {
  private readonly base = `${environment.apiUrl}/matiere-niveau`;

  constructor(private http: HttpClient) {}

  findByMatiere(matiereId: string): Observable<MatiereNiveauDto[]> {
    return this.http.get<MatiereNiveauDto[]>(`${this.base}/matiere/${matiereId}`);
  }

  findByNiveau(niveauId: string): Observable<MatiereNiveauDto[]> {
    return this.http.get<MatiereNiveauDto[]>(`${this.base}/niveau/${niveauId}`);
  }

  create(dto: Omit<MatiereNiveauDto, 'id'>): Observable<MatiereNiveauDto> {
    return this.http.post<MatiereNiveauDto>(this.base, dto);
  }

  update(id: string, dto: Omit<MatiereNiveauDto, 'id'>): Observable<MatiereNiveauDto> {
    return this.http.put<MatiereNiveauDto>(`${this.base}/${id}`, dto);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
