import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AbsenceEleveDto, ResumeAbsencesDto } from '../models/api/absence-eleve.model';

/** Journal d'absences de l'espace élève/parent - cf. EspaceEleveAbsenceController côté backend. */
@Injectable({ providedIn: 'root' })
export class AbsenceEleveService {
  private readonly base = `${environment.apiUrl}/espace-eleve/absences`;

  constructor(private http: HttpClient) {}

  findMesAbsences(options?: { eleveId?: string; matiereId?: string; periodeId?: string }): Observable<AbsenceEleveDto[]> {
    let params = new HttpParams();
    if (options?.eleveId) params = params.set('eleveId', options.eleveId);
    if (options?.matiereId) params = params.set('matiereId', options.matiereId);
    if (options?.periodeId) params = params.set('periodeId', options.periodeId);
    return this.http.get<AbsenceEleveDto[]>(this.base, { params });
  }

  resume(eleveId?: string): Observable<ResumeAbsencesDto> {
    let params = new HttpParams();
    if (eleveId) params = params.set('eleveId', eleveId);
    return this.http.get<ResumeAbsencesDto>(`${this.base}/resume`, { params });
  }
}
