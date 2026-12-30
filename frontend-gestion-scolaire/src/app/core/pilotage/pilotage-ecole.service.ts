import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AnneeResultatsDto, EtatDemandeDto, EtatDemandeSaisieDto, EtatStatistiqueDto, ResultatsPeriodeDto, TableauDirectionDto } from './pilotage-ecole.model';

type Format = 'pdf' | 'excel';

/** Tableau de la direction, statistiques et états d'une école. */
@Injectable({ providedIn: 'root' })
export class PilotageEcoleService {
  private readonly http = inject(HttpClient);
  private readonly api = `${environment.apiUrl}/pilotage`;

  tableau(): Observable<TableauDirectionDto> {
    return this.http.get<TableauDirectionDto>(`${this.api}/tableau`);
  }

  synthese(): Observable<Blob> {
    return this.http.get(`${this.api}/synthese`, { responseType: 'blob' });
  }

  reglages(): Observable<{ jourSynthese: number }> {
    return this.http.get<{ jourSynthese: number }>(`${this.api}/reglages`);
  }

  regler(jourSynthese: number): Observable<void> {
    return this.http.put<void>(`${this.api}/reglages`, { jourSynthese });
  }

  resultats(periodeId: string): Observable<ResultatsPeriodeDto> {
    return this.http.get<ResultatsPeriodeDto>(`${this.api}/resultats`, { params: { periodeId } });
  }

  resultatsFichier(periodeId: string, format: Format): Observable<Blob> {
    return this.http.get(`${this.api}/resultats/${format}`, { params: { periodeId }, responseType: 'blob' });
  }

  annees(): Observable<AnneeResultatsDto[]> {
    return this.http.get<AnneeResultatsDto[]>(`${this.api}/annees`);
  }

  anneesExcel(): Observable<Blob> {
    return this.http.get(`${this.api}/annees/excel`, { responseType: 'blob' });
  }

  // --- États pour l'administration ---

  etats(): Observable<EtatDemandeDto[]> {
    return this.http.get<EtatDemandeDto[]>(`${this.api}/etats`);
  }

  demander(e: EtatDemandeSaisieDto): Observable<string> {
    return this.http.post<string>(`${this.api}/etats`, e);
  }

  transmettre(id: string, remarque: string): Observable<void> {
    return this.http.post<void>(`${this.api}/etats/${id}/transmettre`, { remarque });
  }

  retirer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.api}/etats/${id}`);
  }

  /** Celui d'une demande, ou l'école à une date. */
  etat(quoi: string | { anneeId: string; au: string }): Observable<EtatStatistiqueDto> {
    return typeof quoi === 'string' ? this.http.get<EtatStatistiqueDto>(`${this.api}/etats/${quoi}`) : this.http.get<EtatStatistiqueDto>(`${this.api}/etats/apercu`, { params: quoi });
  }

  etatFichier(quoi: string | { anneeId: string; au: string }, format: Format): Observable<Blob> {
    return typeof quoi === 'string' ? this.http.get(`${this.api}/etats/${quoi}/${format}`, { responseType: 'blob' }) : this.http.get(`${this.api}/etats/apercu/${format}`, { params: quoi, responseType: 'blob' });
  }
}
