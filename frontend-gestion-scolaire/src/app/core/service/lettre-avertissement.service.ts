import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LettreAvertissementDto } from '../models/api/lettre-avertissement.model';

/** Édition et archivage de lettres d'avertissement pour absences répétées, destinées aux parents - cf. ABS-08. */
@Injectable({ providedIn: 'root' })
export class LettreAvertissementService {
  private readonly base = `${environment.apiUrl}/lettres-avertissement`;

  constructor(private http: HttpClient) {}

  /** Texte pré-rempli (modèle établissement + données réelles de l'élève) à proposer à l'édition. */
  apercu(eleveId: string, debut: string, fin: string): Observable<{ contenu: string }> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get<{ contenu: string }>(`${this.base}/eleve/${eleveId}/apercu`, { params });
  }

  generer(payload: { eleveId: string; debut: string; fin: string; contenu: string; saisiParId: string }): Observable<LettreAvertissementDto> {
    return this.http.post<LettreAvertissementDto>(this.base, payload);
  }

  findByEleve(eleveId: string): Observable<LettreAvertissementDto[]> {
    return this.http.get<LettreAvertissementDto[]>(`${this.base}/eleve/${eleveId}`);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de lien direct). */
  telechargerPdf(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/pdf`, { responseType: 'blob' });
  }
}
