import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DepenseDto, StatistiqueDepenseDto } from '../models/api/depense.model';

/**
 * Suivi des dépenses de l'établissement (salaires, factures, fournitures, entretien...) - cf.
 * signalement "pas de partie dédiée aux dépenses, seulement les paiements reçus des élèves".
 */
@Injectable({ providedIn: 'root' })
export class DepenseService {
  private readonly base = `${environment.apiUrl}/depenses`;

  constructor(private http: HttpClient) {}

  findByAnneeScolaire(anneeScolaireId: string): Observable<DepenseDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<DepenseDto[]>(this.base, { params });
  }

  statistiques(anneeScolaireId: string): Observable<StatistiqueDepenseDto> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<StatistiqueDepenseDto>(`${this.base}/statistiques`, { params });
  }

  /** numeroRecu n'existe pas ici, mais nomFichierJustificatif suit la même logique : jamais envoyé par le client. */
  create(dto: Omit<DepenseDto, 'id' | 'nomFichierJustificatif'>): Observable<DepenseDto> {
    return this.http.post<DepenseDto>(this.base, dto);
  }

  update(id: string, dto: Omit<DepenseDto, 'id' | 'nomFichierJustificatif'>): Observable<DepenseDto> {
    return this.http.put<DepenseDto>(`${this.base}/${id}`, dto);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  uploaderJustificatif(id: string, fichier: File): Observable<DepenseDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<DepenseDto>(`${this.base}/${id}/justificatif`, formData);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de lien direct). */
  previsualiserJustificatif(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/justificatif`, { responseType: 'blob' });
  }
}
