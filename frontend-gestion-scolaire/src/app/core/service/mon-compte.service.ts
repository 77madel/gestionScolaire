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

  changerMotDePasse(dto: ChangerMonMotDePasseDto): Observable<void> {
    return this.http.post<void>(`${this.base}/mot-de-passe`, dto);
  }
}
