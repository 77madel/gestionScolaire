import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AnneeScolaireDto } from '../models/api/annee-scolaire.model';

@Injectable({ providedIn: 'root' })
export class AnneeScolaireService {
  private readonly base = `${environment.apiUrl}/annees-scolaires`;

  constructor(private http: HttpClient) {}

  findActive(): Observable<AnneeScolaireDto> {
    return this.http.get<AnneeScolaireDto>(`${this.base}/active`);
  }

  findById(id: string): Observable<AnneeScolaireDto> {
    return this.http.get<AnneeScolaireDto>(`${this.base}/${id}`);
  }

  findAll(): Observable<AnneeScolaireDto[]> {
    return this.http.get<AnneeScolaireDto[]>(this.base);
  }

  create(annee: Omit<AnneeScolaireDto, 'id'>): Observable<AnneeScolaireDto> {
    return this.http.post<AnneeScolaireDto>(this.base, annee);
  }

  update(id: string, annee: Omit<AnneeScolaireDto, 'id'>): Observable<AnneeScolaireDto> {
    return this.http.put<AnneeScolaireDto>(`${this.base}/${id}`, annee);
  }

  /** Active cette année (l'ancienne année active est automatiquement archivée côté serveur). */
  activer(id: string): Observable<AnneeScolaireDto> {
    return this.http.post<AnneeScolaireDto>(`${this.base}/${id}/activer`, {});
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
