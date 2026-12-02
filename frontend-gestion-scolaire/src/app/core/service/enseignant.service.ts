import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { EnseignantCreationDto, EnseignantDto } from '../models/api/enseignant.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class EnseignantService {
  private readonly base = `${environment.apiUrl}/enseignants`;

  constructor(private http: HttpClient) {}

  findAll(options?: { q?: string; page?: number; size?: number }): Observable<Page<EnseignantDto>> {
    let params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    if (options?.q) params = params.set('q', options.q);
    return this.http.get<Page<EnseignantDto>>(this.base, { params });
  }

  findById(id: string): Observable<EnseignantDto> {
    return this.http.get<EnseignantDto>(`${this.base}/${id}`);
  }

  /** Résout l'enseignant lié au compte utilisateur connecté - sert à "mes cours du jour" (cf. ABS-01). */
  findParUtilisateur(utilisateurId: string): Observable<EnseignantDto> {
    return this.http.get<EnseignantDto>(`${this.base}/par-utilisateur/${utilisateurId}`);
  }

  create(enseignant: Omit<EnseignantDto, 'id'>): Observable<EnseignantDto> {
    return this.http.post<EnseignantDto>(this.base, enseignant);
  }

  /** Crée la fiche enseignant et son compte de connexion ensemble - cf. Enseignant.utilisateur. */
  creerAvecCompte(dto: EnseignantCreationDto): Observable<EnseignantDto> {
    return this.http.post<EnseignantDto>(`${this.base}/creer-avec-compte`, dto);
  }

  update(id: string, enseignant: Omit<EnseignantDto, 'id'>): Observable<EnseignantDto> {
    return this.http.put<EnseignantDto>(`${this.base}/${id}`, enseignant);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
