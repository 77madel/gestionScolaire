import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ReglesEvaluationDto } from '../evaluations/evaluations.model';
import { telecharger } from '../telechargement';
import { DecisionJury, DeliberationDto, EtudiantJuryDto, JuryDto, JurySaisie, JurysDto, MonResultatDto, PvDto, PvResumeDto, SimulationDto } from './jurys.model';

/** API des jurys, des procès-verbaux et des relevés de notes. */
@Injectable({ providedIn: 'root' })
export class JurysService {
  private readonly api = `${environment.apiUrl}/universite`;
  private readonly base = `${this.api}/jurys`;

  constructor(private http: HttpClient) {}

  semestre(annee: string, formation: string, semestre: number): Observable<JurysDto> {
    return this.http.get<JurysDto>(this.base, { params: { annee, formation, semestre } });
  }

  miens(): Observable<JuryDto[]> {
    return this.http.get<JuryDto[]>(`${this.base}/miens`);
  }

  constituer(jury: JurySaisie): Observable<JuryDto> {
    return this.http.put<JuryDto>(this.base, jury);
  }

  deliberation(id: string): Observable<DeliberationDto> {
    return this.http.get<DeliberationDto>(`${this.base}/${id}`);
  }

  ouvrir(id: string): Observable<DeliberationDto> {
    return this.http.post<DeliberationDto>(`${this.base}/${id}/ouvrir`, {});
  }

  suspendre(id: string): Observable<JuryDto> {
    return this.http.post<JuryDto>(`${this.base}/${id}/suspendre`, {});
  }

  confirmer(id: string): Observable<DeliberationDto> {
    return this.http.post<DeliberationDto>(`${this.base}/${id}/confirmer`, {});
  }

  ajouterPoints(id: string, inscriptionId: string, ueId: string, points: number, motif: string | null): Observable<EtudiantJuryDto> {
    return this.http.put<EtudiantJuryDto>(`${this.base}/${id}/points`, { inscriptionId, ueId, points, motif });
  }

  decider(id: string, inscriptionId: string, decision: DecisionJury, motif: string | null): Observable<EtudiantJuryDto> {
    return this.http.put<EtudiantJuryDto>(`${this.base}/${id}/decisions`, { inscriptionId, decision, motif });
  }

  simuler(id: string, regles: ReglesEvaluationDto): Observable<SimulationDto> {
    return this.http.post<SimulationDto>(`${this.base}/${id}/simuler`, regles);
  }

  signer(id: string): Observable<JuryDto> {
    return this.http.post<JuryDto>(`${this.base}/${id}/signer`, {});
  }

  /** le absent : tout de suite. */
  publier(id: string, le: string | null): Observable<JuryDto> {
    return this.http.post<JuryDto>(`${this.base}/${id}/publier`, { le });
  }

  rouvrir(id: string, motif: string): Observable<JuryDto> {
    return this.http.post<JuryDto>(`${this.base}/${id}/rouvrir`, { motif });
  }

  pv(id: string): Observable<PvDto> {
    return this.http.get<PvDto>(`${this.api}/proces-verbaux/${id}`);
  }

  telechargerPv(pv: PvResumeDto): void {
    telecharger(this.http.get(`${this.api}/proces-verbaux/${pv.id}/pdf`, { responseType: 'blob' }), `proces-verbal-${pv.numero}.pdf`);
  }

  /** inscriptionIds vide : tous les étudiants du procès-verbal. */
  releves(pvId: string, annee: boolean, inscriptionIds: string[]): Observable<Blob> {
    return this.http.post(`${this.api}/releves`, { pvId, annee, inscriptionIds }, { responseType: 'blob' });
  }

  mesResultats(): Observable<MonResultatDto[]> {
    return this.http.get<MonResultatDto[]>(`${this.api}/mes-resultats`);
  }
}
