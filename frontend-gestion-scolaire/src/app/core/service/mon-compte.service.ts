import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { UtilisateurDto } from '../models/api/utilisateur.model';
import { ChangerMonMotDePasseDto, ProfilUpdateDto } from '../models/api/mon-compte.model';

@Injectable({ providedIn: 'root' })
export class MonCompteService {
  private readonly base = `${environment.apiUrl}/mon-compte`;

  constructor(private http: HttpClient) {}

  consulter(): Observable<UtilisateurDto> {
    return this.http.get<UtilisateurDto>(this.base);
  }

  modifier(dto: ProfilUpdateDto): Observable<UtilisateurDto> {
    return this.http.put<UtilisateurDto>(this.base, dto);
  }

  uploaderPhoto(fichier: File): Observable<UtilisateurDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<UtilisateurDto>(`${this.base}/photo`, formData);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de <img src> direct). */
  obtenirPhoto(): Observable<Blob> {
    return this.http.get(`${this.base}/photo`, { responseType: 'blob' });
  }

  changerMotDePasse(dto: ChangerMonMotDePasseDto): Observable<void> {
    return this.http.post<void>(`${this.base}/mot-de-passe`, dto);
  }
}
