import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DemandeDonneesDto, DemandesDonneesDto, DureeDto, IncidentDonneesDto, InfoDonneesDto, PageDonneesDto, TypeDemandeDonnees, TypeDonneeConservee } from './donnees-ecole.model';

/** Protection des données : la direction, la famille, et la page publique. */
@Injectable({ providedIn: 'root' })
export class DonneesEcoleService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/donnees-ecole`;
  private readonly famille = `${environment.apiUrl}/espace-eleve/donnees`;

  page(ecole: string): Observable<PageDonneesDto> {
    return this.http.get<PageDonneesDto>(`${environment.apiUrl}/public/donnees-ecole/${encodeURIComponent(ecole)}`);
  }

  // --- Famille ---

  lesMiennes(eleveId: string): Observable<DemandeDonneesDto[]> {
    return this.http.get<DemandeDonneesDto[]>(`${this.famille}/${eleveId}`);
  }

  demander(eleveId: string, type: TypeDemandeDonnees, message: string | null): Observable<void> {
    return this.http.post<void>(`${this.famille}/${eleveId}`, { type, message });
  }

  dossier(eleveId: string, id: string): Observable<Blob> {
    return this.http.get(`${this.famille}/${eleveId}/${id}/dossier`, { responseType: 'blob' });
  }

  // --- Direction ---

  demandes(): Observable<DemandesDonneesDto> {
    return this.http.get<DemandesDonneesDto>(`${this.api}/demandes`);
  }

  papier(demande: { eleveId: string; demandeur: string; type: TypeDemandeDonnees; message: string | null }): Observable<void> {
    return this.http.post<void>(`${this.api}/demandes`, demande);
  }

  repondre(id: string, accepte: boolean, reponse: string): Observable<void> {
    return this.http.post<void>(`${this.api}/demandes/${id}/reponse`, { accepte, reponse });
  }

  incidents(): Observable<IncidentDonneesDto[]> {
    return this.http.get<IncidentDonneesDto[]>(`${this.api}/incidents`);
  }

  enregistrerIncident(i: IncidentDonneesDto): Observable<unknown> {
    return i.id ? this.http.put(`${this.api}/incidents/${i.id}`, i) : this.http.post(`${this.api}/incidents`, i);
  }

  durees(): Observable<DureeDto[]> {
    return this.http.get<DureeDto[]>(`${this.api}/durees`);
  }

  /** Ce que cette durée effacerait aujourd'hui. */
  compter(type: TypeDonneeConservee, mois: number): Observable<number> {
    return this.http.get<number>(`${this.api}/durees/${type}`, { params: { mois } });
  }

  reglerDuree(type: TypeDonneeConservee, mois: number | null): Observable<void> {
    return this.http.put<void>(`${this.api}/durees/${type}`, { mois });
  }

  information(): Observable<InfoDonneesDto> {
    return this.http.get<InfoDonneesDto>(`${this.api}/information`);
  }

  informer(info: InfoDonneesDto): Observable<void> {
    return this.http.put<void>(`${this.api}/information`, info);
  }
}
