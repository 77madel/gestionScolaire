import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AffectationEnseignantDto } from '../models/api/affectation-enseignant.model';

@Injectable({ providedIn: 'root' })
export class AffectationEnseignantService {
  private readonly base = `${environment.apiUrl}/affectations-enseignants`;

  constructor(private http: HttpClient) {}

  findByEnseignant(enseignantId: string, anneeScolaireId: string): Observable<AffectationEnseignantDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<AffectationEnseignantDto[]>(`${this.base}/enseignant/${enseignantId}`, { params });
  }

  findByClasse(classeId: string, anneeScolaireId: string): Observable<AffectationEnseignantDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<AffectationEnseignantDto[]>(`${this.base}/classe/${classeId}`, { params });
  }

  /** La charge horaire de l'enseignant est automatiquement contrôlée côté serveur si une limite est renseignée sur sa fiche (cf. CLS-06). */
  affecter(payload: Omit<AffectationEnseignantDto, 'id' | 'codeRegroupement'>): Observable<AffectationEnseignantDto> {
    return this.http.post<AffectationEnseignantDto>(this.base, payload);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
