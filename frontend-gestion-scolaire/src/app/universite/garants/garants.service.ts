import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MonCompteDto } from '../finances/finances.model';
import { MonResultatDto } from '../jurys/jurys.model';
import { MesAbsencesDto } from '../presences/presences.model';
import { telecharger } from '../telechargement';
import { AccordDto, EtudiantGarantDto, EtudiantSuiviDto, GarantDto, GarantSaisieDto, MonGarantDto } from './garants.model';

/** API des garants : pour la scolarité, pour l'étudiant et pour le garant lui-même. */
@Injectable({ providedIn: 'root' })
export class GarantsService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient) {}

  // --- Scolarité ---

  garants(): Observable<GarantDto[]> {
    return this.http.get<GarantDto[]>(`${this.base}/garants`);
  }

  etudiant(matricule: string): Observable<EtudiantGarantDto> {
    return this.http.get<EtudiantGarantDto>(`${this.base}/garants/etudiant`, { params: { matricule } });
  }

  creer(saisie: GarantSaisieDto): Observable<GarantDto> {
    return this.http.post<GarantDto>(`${this.base}/garants`, saisie);
  }

  accordEcrit(id: string, accord: AccordDto): Observable<GarantDto> {
    return this.http.put<GarantDto>(`${this.base}/garants/${id}/accord`, accord);
  }

  renvoyerActivation(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/garants/${id}/activation`, null);
  }

  retirer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/garants/${id}`);
  }

  reglage(): Observable<{ majorite: number }> {
    return this.http.get<{ majorite: number }>(`${this.base}/reglage-garants`);
  }

  regler(majorite: number): Observable<{ majorite: number }> {
    return this.http.put<{ majorite: number }>(`${this.base}/reglage-garants`, { majorite });
  }

  // --- Étudiant ---

  miens(): Observable<MonGarantDto[]> {
    return this.http.get<MonGarantDto[]>(`${this.base}/mes-garants`);
  }

  autoriser(id: string, accord: AccordDto): Observable<MonGarantDto> {
    return this.http.put<MonGarantDto>(`${this.base}/mes-garants/${id}`, accord);
  }

  // --- Garant ---

  suivis(): Observable<EtudiantSuiviDto[]> {
    return this.http.get<EtudiantSuiviDto[]>(`${this.base}/garant/etudiants`);
  }

  resultats(id: string): Observable<MonResultatDto[]> {
    return this.http.get<MonResultatDto[]>(`${this.base}/garant/etudiants/${id}/resultats`);
  }

  paiements(id: string): Observable<MonCompteDto[]> {
    return this.http.get<MonCompteDto[]>(`${this.base}/garant/etudiants/${id}/paiements`);
  }

  absences(id: string): Observable<MesAbsencesDto> {
    return this.http.get<MesAbsencesDto>(`${this.base}/garant/etudiants/${id}/absences`);
  }

  telechargerRecu(id: string, inscriptionId: string, versementId: string, numero: string): void {
    telecharger(this.http.get(`${this.base}/garant/etudiants/${id}/paiements/${inscriptionId}/${versementId}/recu`, { responseType: 'blob' }), `recu-${numero}.pdf`);
  }
}
