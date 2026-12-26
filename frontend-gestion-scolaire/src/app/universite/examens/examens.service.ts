import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import { ExamenDto, ExamensDto, OrganisationSaisie, SurveillanceDto } from './examens.model';

/** API de l'organisation des examens. */
@Injectable({ providedIn: 'root' })
export class ExamensService {
  private readonly api = `${environment.apiUrl}/universite`;
  private readonly base = `${this.api}/examens`;

  constructor(private http: HttpClient) {}

  semestre(annee: string, formation: string, semestre: number): Observable<ExamensDto> {
    return this.http.get<ExamensDto>(this.base, { params: { annee, formation, semestre } });
  }

  organiser(id: string, organisation: OrganisationSaisie): Observable<ExamenDto> {
    return this.http.put<ExamenDto>(`${this.base}/${id}`, organisation);
  }

  publier(id: string): Observable<ExamenDto> {
    return this.http.post<ExamenDto>(`${this.base}/${id}/publier`, {});
  }

  retirer(id: string): Observable<ExamenDto> {
    return this.http.delete<ExamenDto>(`${this.base}/${id}`);
  }

  mesSurveillances(): Observable<SurveillanceDto[]> {
    return this.http.get<SurveillanceDto[]>(`${this.api}/mes-surveillances`);
  }

  telechargerEmargement(id: string, nom: string, salle?: string): void {
    telecharger(this.http.get(`${this.base}/${id}/emargement`, { params: salle ? { salle } : {}, responseType: 'blob' }), `emargement-${nom}.pdf`);
  }

  telechargerEtiquettes(id: string, nom: string): void {
    telecharger(this.http.get(`${this.base}/${id}/etiquettes`, { responseType: 'blob' }), `etiquettes-${nom}.pdf`);
  }

  telechargerConvocations(annee: string, formation: string, semestre: number, session: number): void {
    telecharger(this.http.get(`${this.base}/convocations`, { params: { annee, formation, semestre, session }, responseType: 'blob' }), `convocations-S${semestre}.pdf`);
  }

  telechargerMaConvocation(): void {
    telecharger(this.http.get(`${this.api}/mes-epreuves/convocation`, { responseType: 'blob' }), 'convocation.pdf');
  }
}
