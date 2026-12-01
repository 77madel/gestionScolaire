import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { EtablissementDto } from '../models/api/etablissement.model';

@Injectable({ providedIn: 'root' })
export class EtablissementService {
  private readonly base = `${environment.apiUrl}/etablissement`;

  constructor(private http: HttpClient) {}

  getConfiguration(): Observable<EtablissementDto> {
    return this.http.get<EtablissementDto>(this.base);
  }

  update(id: string, dto: EtablissementDto): Observable<EtablissementDto> {
    return this.http.put<EtablissementDto>(`${this.base}/${id}`, dto);
  }

  uploaderLogo(id: string, fichier: File): Observable<EtablissementDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<EtablissementDto>(`${this.base}/${id}/logo`, formData);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de <img src> direct). */
  obtenirLogo(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/logo`, { responseType: 'blob' });
  }

  uploaderMaquetteBulletin(id: string, fichier: File): Observable<EtablissementDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<EtablissementDto>(`${this.base}/${id}/maquette-bulletin`, formData);
  }

  obtenirMaquetteBulletin(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/maquette-bulletin`, { responseType: 'blob' });
  }
}
