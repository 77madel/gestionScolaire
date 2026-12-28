import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import {
  AffectationSaisieDto,
  ChargeEnseignantDto,
  FiltrePlanning,
  IndisponibiliteDto,
  JourFerieDto,
  PlanningDto,
  PropositionDemandeDto,
  PropositionDto,
  RattrapageDto,
  SeanceDto,
  SeanceSaisieDto,
  SemestrePlanningDto,
  VerificationDto,
} from './planning.model';

/** API de l'emploi du temps de l'université. */
@Injectable({ providedIn: 'root' })
export class PlanningService {
  private readonly base = `${environment.apiUrl}/universite/planning`;
  private readonly mien = `${environment.apiUrl}/universite/mon-planning`;

  constructor(private http: HttpClient) {}

  planning(filtre: FiltrePlanning): Observable<PlanningDto> {
    return this.http.get<PlanningDto>(`${this.base}/seances`, { params: this.params(filtre) });
  }

  semestre(annee: string, formation: string, semestre: number): Observable<SemestrePlanningDto> {
    return this.http.get<SemestrePlanningDto>(`${this.base}/semestre`, { params: { annee, formation, semestre } });
  }

  verifier(saisie: SeanceSaisieDto, seance: string | null): Observable<VerificationDto> {
    return this.http.post<VerificationDto>(`${this.base}/seances/verifier`, saisie, { params: seance ? { seance } : {} });
  }

  creer(saisie: SeanceSaisieDto): Observable<SeanceDto[]> {
    return this.http.post<SeanceDto[]>(`${this.base}/seances`, saisie);
  }

  modifier(id: string, saisie: SeanceSaisieDto, suivantes: boolean): Observable<SeanceDto[]> {
    return this.http.put<SeanceDto[]>(`${this.base}/seances/${id}`, saisie, { params: { suivantes } });
  }

  retirer(id: string, motif: string | null, suivantes: boolean): Observable<void> {
    return this.http.post<void>(`${this.base}/seances/${id}/retirer`, { motif, suivantes });
  }

  reporter(id: string, motif: string): Observable<SeanceDto> {
    return this.http.post<SeanceDto>(`${this.base}/seances/${id}/reporter`, { motif });
  }

  rattraper(id: string, saisie: RattrapageDto): Observable<SeanceDto> {
    return this.http.post<SeanceDto>(`${this.base}/seances/${id}/rattrapage`, saisie);
  }

  declarer(id: string, faite: boolean): Observable<SeanceDto> {
    return this.http.post<SeanceDto>(`${this.base}/seances/${id}/faite`, { faite });
  }

  publier(anneeId: string, formationId: string, semestre: number): Observable<{ seances: number }> {
    return this.http.post<{ seances: number }>(`${this.base}/publier`, { anneeId, formationId, semestre });
  }

  /** Place les heures qui restent, sans rien publier. */
  proposer(anneeId: string, formationId: string, semestre: number, demande: PropositionDemandeDto): Observable<PropositionDto> {
    return this.http.post<PropositionDto>(`${this.base}/seances/proposition`, { ...demande, anneeId, formationId, semestre });
  }

  effacerBrouillons(anneeId: string, formationId: string, semestre: number): Observable<{ seances: number }> {
    return this.http.post<{ seances: number }>(`${this.base}/seances/brouillons/effacer`, { anneeId, formationId, semestre });
  }

  affecter(affectation: AffectationSaisieDto): Observable<void> {
    return this.http.post<void>(`${this.base}/affectations`, affectation);
  }

  /** Service de l'enseignant avec cette affectation, sans l'enregistrer. */
  charge(affectation: AffectationSaisieDto): Observable<ChargeEnseignantDto> {
    return this.http.post<ChargeEnseignantDto>(`${this.base}/affectations/charge`, affectation);
  }

  retirerAffectation(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/affectations/${id}`);
  }

  joursFeries(): Observable<JourFerieDto[]> {
    return this.http.get<JourFerieDto[]>(`${this.base}/jours-feries`);
  }

  ajouterJourFerie(jour: JourFerieDto): Observable<JourFerieDto> {
    return this.http.post<JourFerieDto>(`${this.base}/jours-feries`, jour);
  }

  indisponibilites(): Observable<IndisponibiliteDto[]> {
    return this.http.get<IndisponibiliteDto[]>(`${this.base}/indisponibilites`);
  }

  ajouterIndisponibilite(saisie: IndisponibiliteDto): Observable<IndisponibiliteDto> {
    return this.http.post<IndisponibiliteDto>(`${this.base}/indisponibilites`, saisie);
  }

  supprimerContrainte(type: 'jours-feries' | 'indisponibilites', id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${type}/${id}`);
  }

  telecharger(document: 'pdf' | 'calendrier', filtre: FiltrePlanning): void {
    this.document(`${this.base}/${document}`, document, this.params(filtre));
  }

  // --- Étudiant ou enseignant connecté ---

  monPlanning(du: string, au: string): Observable<PlanningDto> {
    return this.http.get<PlanningDto>(this.mien, { params: { du, au } });
  }

  telechargerMien(document: 'pdf' | 'calendrier', du: string, au: string): void {
    this.document(`${this.mien}/${document}`, document, { du, au });
  }

  private document(adresse: string, type: 'pdf' | 'calendrier', params: Record<string, string | number>): void {
    telecharger(this.http.get(adresse, { params, responseType: 'blob' }), type === 'pdf' ? `emploi-du-temps-${params['du']}.pdf` : 'emploi-du-temps.ics',
      undefined, 'Vérifiez que des séances sont publiées pour cette période.');
  }

  private params(filtre: FiltrePlanning): Record<string, string | number> {
    return Object.fromEntries(Object.entries(filtre).filter((e): e is [string, string | number] => e[1] !== null && e[1] !== ''));
  }
}
