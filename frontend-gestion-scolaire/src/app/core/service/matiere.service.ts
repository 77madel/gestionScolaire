import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MatiereDto } from '../models/api/matiere.model';

@Injectable({ providedIn: 'root' })
export class MatiereService {
  private readonly base = `${environment.apiUrl}/matieres`;

  constructor(private http: HttpClient) {}

  findAll(): Observable<MatiereDto[]> {
    return this.http.get<MatiereDto[]>(this.base);
  }

  findById(id: string): Observable<MatiereDto> {
    return this.http.get<MatiereDto>(`${this.base}/${id}`);
  }

  create(matiere: Omit<MatiereDto, 'id'>): Observable<MatiereDto> {
    return this.http.post<MatiereDto>(this.base, matiere);
  }

  update(id: string, matiere: Omit<MatiereDto, 'id'>): Observable<MatiereDto> {
    return this.http.put<MatiereDto>(`${this.base}/${id}`, matiere);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
