import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { TypePieceJustificative } from '../models/api/enums';
import { Page } from '../models/api/page.model';
import {
  AccesPreinscriptionDto,
  AccueilPreinscriptionDto,
  DemandePreinscriptionDto,
  PreinscriptionDto,
  StatutPreinscription,
  SuiviPreinscriptionDto,
} from '../models/api/preinscription.model';

@Injectable({ providedIn: 'root' })
export class PreinscriptionService {
  private readonly base = `${environment.apiUrl}/preinscriptions`;

  constructor(private http: HttpClient) {}

  // --- Page publique : aucun compte, chaque demande se suit avec son numéro et son code ---

  accueil(ecole: string): Observable<AccueilPreinscriptionDto> {
    return this.http.get<AccueilPreinscriptionDto>(this.public(ecole));
  }

  deposer(ecole: string, demande: DemandePreinscriptionDto): Observable<AccesPreinscriptionDto> {
    return this.http.post<AccesPreinscriptionDto>(this.public(ecole), demande);
  }

  suivre(ecole: string, acces: AccesPreinscriptionDto): Observable<SuiviPreinscriptionDto> {
    return this.http.get<SuiviPreinscriptionDto>(`${this.public(ecole)}/suivi`, this.options(acces));
  }

  joindre(ecole: string, acces: AccesPreinscriptionDto, type: TypePieceJustificative, fichier: File): Observable<SuiviPreinscriptionDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    corps.append('type', type);
    return this.http.post<SuiviPreinscriptionDto>(`${this.public(ecole)}/pieces`, corps, this.options(acces));
  }

  private public(ecole: string): string {
    return `${environment.apiUrl}/public/preinscriptions/${encodeURIComponent(ecole)}`;
  }

  /** En en-têtes et non dans l'adresse, qui resterait dans l'historique du navigateur. */
  private options(acces: AccesPreinscriptionDto) {
    return { headers: { 'X-Preinscription-Numero': acces.numero.trim(), 'X-Preinscription-Code': acces.code.trim() } };
  }

  // --- Secrétariat ---

  lister(statut: StatutPreinscription, page = 0): Observable<Page<PreinscriptionDto>> {
    return this.http.get<Page<PreinscriptionDto>>(this.base, { params: { statut, page } });
  }

  accepter(id: string, classeId: string, eleveId: string | null): Observable<{ inscriptionId: string }> {
    return this.http.post<{ inscriptionId: string }>(`${this.base}/${id}/accepter`, { classeId, eleveId });
  }

  refuser(id: string, motif: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/refuser`, { motif });
  }

  piece(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/pieces/${id}`, { responseType: 'blob' });
  }
}
