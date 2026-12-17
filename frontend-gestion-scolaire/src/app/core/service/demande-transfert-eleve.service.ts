import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DemandeTransfertEleveDto } from '../models/api/demande-transfert-eleve.model';

@Injectable({ providedIn: 'root' })
export class DemandeTransfertEleveService {
  private readonly base = `${environment.apiUrl}/demandes-transfert`;

  constructor(private http: HttpClient) {}

  proposer(payload: { eleveId: string; etablissementDestinationId: string; motif?: string; utilisateurProposantId: string }): Observable<DemandeTransfertEleveDto> {
    let params = new HttpParams()
      .set('eleveId', payload.eleveId)
      .set('etablissementDestinationId', payload.etablissementDestinationId)
      .set('utilisateurProposantId', payload.utilisateurProposantId);
    if (payload.motif) params = params.set('motif', payload.motif);
    return this.http.post<DemandeTransfertEleveDto>(`${this.base}/proposer`, null, { params });
  }

  accepter(id: string, utilisateurTraitantId: string): Observable<DemandeTransfertEleveDto> {
    const params = new HttpParams().set('utilisateurTraitantId', utilisateurTraitantId);
    return this.http.post<DemandeTransfertEleveDto>(`${this.base}/${id}/accepter`, null, { params });
  }

  refuser(id: string, utilisateurTraitantId: string, commentaire?: string): Observable<DemandeTransfertEleveDto> {
    let params = new HttpParams().set('utilisateurTraitantId', utilisateurTraitantId);
    if (commentaire) params = params.set('commentaire', commentaire);
    return this.http.post<DemandeTransfertEleveDto>(`${this.base}/${id}/refuser`, null, { params });
  }

  /** Retire une demande encore en attente - seul l'établissement à l'origine peut l'annuler. */
  annuler(id: string, utilisateurAnnulantId: string): Observable<DemandeTransfertEleveDto> {
    const params = new HttpParams().set('utilisateurAnnulantId', utilisateurAnnulantId);
    return this.http.post<DemandeTransfertEleveDto>(`${this.base}/${id}/annuler`, null, { params });
  }

  entrantes(): Observable<DemandeTransfertEleveDto[]> {
    return this.http.get<DemandeTransfertEleveDto[]>(`${this.base}/entrantes`);
  }

  sortantes(): Observable<DemandeTransfertEleveDto[]> {
    return this.http.get<DemandeTransfertEleveDto[]>(`${this.base}/sortantes`);
  }
}
