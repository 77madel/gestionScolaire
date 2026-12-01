import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { SalleDto } from '../models/api/salle.model';

@Injectable({ providedIn: 'root' })
export class SalleService {
  private readonly base = `${environment.apiUrl}/salles`;

  constructor(private http: HttpClient) {}

  findAll(): Observable<SalleDto[]> {
    return this.http.get<SalleDto[]>(this.base);
  }

  findById(id: string): Observable<SalleDto> {
    return this.http.get<SalleDto>(`${this.base}/${id}`);
  }

  create(salle: Omit<SalleDto, 'id'>): Observable<SalleDto> {
    return this.http.post<SalleDto>(this.base, salle);
  }

  update(id: string, salle: Omit<SalleDto, 'id'>): Observable<SalleDto> {
    return this.http.put<SalleDto>(`${this.base}/${id}`, salle);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
