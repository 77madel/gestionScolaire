import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { RoleCree, UtilisateurCreateDto, UtilisateurDto } from '../models/api/utilisateur.model';
import { Page } from '../models/api/page.model';
import { Role } from '../models/api/enums';

@Injectable({ providedIn: 'root' })
export class UtilisateurService {
  private readonly base = `${environment.apiUrl}/utilisateurs`;

  constructor(private http: HttpClient) {}

  findAll(options?: { role?: Role; page?: number; size?: number }): Observable<Page<UtilisateurDto>> {
    let params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    if (options?.role) params = params.set('role', options.role);
    return this.http.get<Page<UtilisateurDto>>(this.base, { params });
  }

  rolesCrees(): Observable<RoleCree[]> {
    return this.http.get<RoleCree[]>(`${this.base}/roles-crees`);
  }

  findById(id: string): Observable<UtilisateurDto> {
    return this.http.get<UtilisateurDto>(`${this.base}/${id}`);
  }

  create(utilisateur: UtilisateurCreateDto): Observable<UtilisateurDto> {
    return this.http.post<UtilisateurDto>(this.base, utilisateur);
  }

  update(id: string, utilisateur: Omit<UtilisateurDto, 'id' | 'statutActif' | 'dateCreation' | 'derniereConnexion' | 'codeProvisoireExpireLe' | 'nomRole'>): Observable<UtilisateurDto> {
    return this.http.put<UtilisateurDto>(`${this.base}/${id}`, utilisateur);
  }

  /** Nouveau lien par e-mail, ou nouveau code par SMS. */
  renvoyerIdentifiants(id: string): Observable<UtilisateurDto> {
    return this.http.post<UtilisateurDto>(`${this.base}/${id}/identifiants`, {});
  }

  activer(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/activer`, {});
  }

  desactiver(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/desactiver`, {});
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
