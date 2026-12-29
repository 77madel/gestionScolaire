import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PieceJustificativeDto, StatutPiece } from '../models/api/piece-justificative.model';
import { TypePieceJustificative } from '../models/api/enums';

@Injectable({ providedIn: 'root' })
export class PieceJustificativeService {
  private readonly base = `${environment.apiUrl}/pieces-justificatives`;

  constructor(private http: HttpClient) {}

  findByInscription(inscriptionId: string): Observable<PieceJustificativeDto[]> {
    return this.http.get<PieceJustificativeDto[]>(`${this.base}/inscription/${inscriptionId}`);
  }

  uploader(inscriptionId: string, type: TypePieceJustificative, fichier: File): Observable<PieceJustificativeDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<PieceJustificativeDto>(
      `${this.base}/inscription/${inscriptionId}?type=${type}`,
      formData,
    );
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de lien direct). */
  previsualiser(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/fichier`, { responseType: 'blob' });
  }

  /** Un refus demande un motif. */
  controler(id: string, statut: StatutPiece, motif = ''): Observable<PieceJustificativeDto> {
    return this.http.post<PieceJustificativeDto>(`${this.base}/${id}/controle`, null, { params: motif ? { statut, motif } : { statut } });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
