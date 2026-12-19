import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CandidatExamenDto, ExamenNational, ResultatExamen } from '../models/api/examen.model';

/** Candidats et résultats du DEF et du BAC (routes absentes si le module n'est pas actif). */
@Injectable({ providedIn: 'root' })
export class ExamenNationalService {
  private readonly base = `${environment.apiUrl}/examens`;

  constructor(private http: HttpClient) {}

  candidats(examen: ExamenNational, anneeScolaireId: string): Observable<CandidatExamenDto[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<CandidatExamenDto[]>(`${this.base}/${examen.toLowerCase()}/candidats`, { params });
  }

  saisirResultat(examen: ExamenNational, eleveId: string, anneeScolaireId: string, resultat: ResultatExamen): Observable<CandidatExamenDto> {
    return this.http.put<CandidatExamenDto>(`${this.base}/${examen.toLowerCase()}/resultats`, { eleveId, anneeScolaireId, resultat });
  }
}
