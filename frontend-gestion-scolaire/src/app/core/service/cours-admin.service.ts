import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CoursAdminDto } from '../models/api/cours.model';

/** CRUD administration/enseignant (/api/cours) - un enseignant ne gère que ses propres cours. */
@Injectable({ providedIn: 'root' })
export class CoursAdminService {
  private readonly base = `${environment.apiUrl}/cours`;

  constructor(private http: HttpClient) {}

  findById(id: string): Observable<CoursAdminDto> {
    return this.http.get<CoursAdminDto>(`${this.base}/${id}`);
  }

  findByEnseignant(enseignantId: string): Observable<CoursAdminDto[]> {
    return this.http.get<CoursAdminDto[]>(`${this.base}/enseignant/${enseignantId}`);
  }

  create(cours: Omit<CoursAdminDto, 'id' | 'dateCreation'>): Observable<CoursAdminDto> {
    return this.http.post<CoursAdminDto>(this.base, cours);
  }

  update(id: string, cours: Omit<CoursAdminDto, 'id' | 'dateCreation'>): Observable<CoursAdminDto> {
    return this.http.put<CoursAdminDto>(`${this.base}/${id}`, cours);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
