import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ChapitreCrudDto } from '../models/api/cours.model';

/** CRUD administration/enseignant (/api/chapitres) - structure plate, pas l'arborescence. */
@Injectable({ providedIn: 'root' })
export class ChapitreService {
  private readonly base = `${environment.apiUrl}/chapitres`;

  constructor(private http: HttpClient) {}

  findByCours(coursId: string): Observable<ChapitreCrudDto[]> {
    return this.http.get<ChapitreCrudDto[]>(`${this.base}/cours/${coursId}`);
  }

  create(chapitre: Omit<ChapitreCrudDto, 'id'>): Observable<ChapitreCrudDto> {
    return this.http.post<ChapitreCrudDto>(this.base, chapitre);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
