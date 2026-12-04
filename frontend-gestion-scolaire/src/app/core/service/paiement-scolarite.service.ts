import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PaiementScolariteDto } from '../models/api/paiement-scolarite.model';

@Injectable({ providedIn: 'root' })
export class PaiementScolariteService {
  private readonly base = `${environment.apiUrl}/paiements-scolarite`;

  constructor(private http: HttpClient) {}

  findByEleveEtAnnee(eleveId: string, anneeScolaireId: string): Observable<PaiementScolariteDto[]> {
    const params = new HttpParams().set('eleveId', eleveId).set('anneeScolaireId', anneeScolaireId);
    return this.http.get<PaiementScolariteDto[]>(this.base, { params });
  }

  /** numeroRecu n'est jamais fourni par le client : il est toujours attribué par le serveur. */
  enregistrer(payload: Omit<PaiementScolariteDto, 'id' | 'numeroRecu'>): Observable<PaiementScolariteDto> {
    return this.http.post<PaiementScolariteDto>(this.base, payload);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
