import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CreneauEdtDto, ParametresGenerationEdt, ResultatGenerationEdt } from '../models/api/creneau-edt.model';

@Injectable({ providedIn: 'root' })
export class CreneauEdtService {
  private readonly base = `${environment.apiUrl}/creneaux-edt`;

  constructor(private http: HttpClient) {}

  findByClasse(classeId: string, anneeScolaireId: string): Observable<CreneauEdtDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<CreneauEdtDto[]>(`${this.base}/classe/${classeId}`, { params });
  }

  findByEnseignant(enseignantId: string, anneeScolaireId: string): Observable<CreneauEdtDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<CreneauEdtDto[]>(`${this.base}/enseignant/${enseignantId}`, { params });
  }

  findBySalle(salleId: string, anneeScolaireId: string): Observable<CreneauEdtDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<CreneauEdtDto[]>(`${this.base}/salle/${salleId}`, { params });
  }

  /** "Mes cours du jour" d'un enseignant, pour lui permettre de faire l'appel - cf. ABS-01. */
  findAujourdhuiEnseignant(enseignantId: string, anneeScolaireId: string): Observable<CreneauEdtDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<CreneauEdtDto[]>(`${this.base}/enseignant/${enseignantId}/aujourdhui`, { params });
  }

  create(creneau: Omit<CreneauEdtDto, 'id'>): Observable<CreneauEdtDto> {
    return this.http.post<CreneauEdtDto>(this.base, creneau);
  }

  update(id: string, creneau: Omit<CreneauEdtDto, 'id'>): Observable<CreneauEdtDto> {
    return this.http.put<CreneauEdtDto>(`${this.base}/${id}`, creneau);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  genererPourClasse(classeId: string, anneeScolaireId: string, parametres: ParametresGenerationEdt): Observable<ResultatGenerationEdt> {
    const params = new HttpParams().set('classeId', classeId).set('anneeScolaireId', anneeScolaireId);
    return this.http.post<ResultatGenerationEdt>(`${this.base}/generer`, parametres, { params });
  }
}
