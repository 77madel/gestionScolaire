import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ClasseDto } from '../models/api/classe.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class ClasseService {
  private readonly base = `${environment.apiUrl}/classes`;

  constructor(private http: HttpClient) {}

  findByAnneeScolaire(anneeScolaireId: string, options?: { niveauId?: string; page?: number; size?: number }): Observable<Page<ClasseDto>> {
    let params = new HttpParams()
      .set('anneeScolaireId', anneeScolaireId)
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    if (options?.niveauId) params = params.set('niveauId', options.niveauId);
    return this.http.get<Page<ClasseDto>>(this.base, { params });
  }

  findById(id: string): Observable<ClasseDto> {
    return this.http.get<ClasseDto>(`${this.base}/${id}`);
  }

  create(classe: Omit<ClasseDto, 'id'>): Observable<ClasseDto> {
    return this.http.post<ClasseDto>(this.base, classe);
  }

  update(id: string, classe: Omit<ClasseDto, 'id'>): Observable<ClasseDto> {
    return this.http.put<ClasseDto>(`${this.base}/${id}`, classe);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
