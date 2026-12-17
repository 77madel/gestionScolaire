import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { GrilleTarifaireDto } from '../models/api/grille-tarifaire.model';

@Injectable({ providedIn: 'root' })
export class GrilleTarifaireService {
  private readonly base = `${environment.apiUrl}/grilles-tarifaires`;

  constructor(private http: HttpClient) {}

  findByAnneeScolaire(anneeScolaireId: string): Observable<GrilleTarifaireDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<GrilleTarifaireDto[]>(this.base, { params });
  }

  create(dto: Omit<GrilleTarifaireDto, 'id' | 'niveauLibelle' | 'classeNom'>): Observable<GrilleTarifaireDto> {
    return this.http.post<GrilleTarifaireDto>(this.base, dto);
  }

  update(id: string, dto: Omit<GrilleTarifaireDto, 'id' | 'niveauLibelle' | 'classeNom'>): Observable<GrilleTarifaireDto> {
    return this.http.put<GrilleTarifaireDto>(`${this.base}/${id}`, dto);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
