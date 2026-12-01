import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { NiveauDto } from '../models/api/niveau.model';

@Injectable({ providedIn: 'root' })
export class NiveauService {
  private readonly base = `${environment.apiUrl}/niveaux`;

  constructor(private http: HttpClient) {}

  findAll(): Observable<NiveauDto[]> {
    return this.http.get<NiveauDto[]>(this.base);
  }

  findById(id: string): Observable<NiveauDto> {
    return this.http.get<NiveauDto>(`${this.base}/${id}`);
  }

  create(niveau: Omit<NiveauDto, 'id'>): Observable<NiveauDto> {
    return this.http.post<NiveauDto>(this.base, niveau);
  }

  update(id: string, niveau: Omit<NiveauDto, 'id'>): Observable<NiveauDto> {
    return this.http.put<NiveauDto>(`${this.base}/${id}`, niveau);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
