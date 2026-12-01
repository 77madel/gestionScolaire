import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { FiliereDto } from '../models/api/filiere.model';

@Injectable({ providedIn: 'root' })
export class FiliereService {
  private readonly base = `${environment.apiUrl}/filieres`;

  constructor(private http: HttpClient) {}

  findAll(): Observable<FiliereDto[]> {
    return this.http.get<FiliereDto[]>(this.base);
  }

  findById(id: string): Observable<FiliereDto> {
    return this.http.get<FiliereDto>(`${this.base}/${id}`);
  }

  create(filiere: Omit<FiliereDto, 'id'>): Observable<FiliereDto> {
    return this.http.post<FiliereDto>(this.base, filiere);
  }

  update(id: string, filiere: Omit<FiliereDto, 'id'>): Observable<FiliereDto> {
    return this.http.put<FiliereDto>(`${this.base}/${id}`, filiere);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
