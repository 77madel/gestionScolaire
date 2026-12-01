import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { SortieEleveDto } from '../models/api/sortie-eleve.model';

@Injectable({ providedIn: 'root' })
export class SortieEleveService {
  private readonly base = `${environment.apiUrl}/sorties-eleves`;

  constructor(private http: HttpClient) {}

  findByEleve(eleveId: string): Observable<SortieEleveDto> {
    return this.http.get<SortieEleveDto>(`${this.base}/eleve/${eleveId}`);
  }

  enregistrer(payload: { eleveId: string; motif: string; dateSortie: string }): Observable<SortieEleveDto> {
    return this.http.post<SortieEleveDto>(this.base, payload);
  }

  uploaderDocument(id: string, fichier: File): Observable<SortieEleveDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<SortieEleveDto>(`${this.base}/${id}/document`, formData);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de lien direct). */
  obtenirDocument(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/document`, { responseType: 'blob' });
  }
}
