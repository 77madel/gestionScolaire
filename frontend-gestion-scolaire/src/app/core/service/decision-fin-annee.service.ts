import { TypeDecision } from '../models/api/enums';
import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DecisionFinAnneeDto } from '../models/api/decision-fin-annee.model';
import { Page } from '../models/api/page.model';

@Injectable({ providedIn: 'root' })
export class DecisionFinAnneeService {
  private readonly base = `${environment.apiUrl}/decisions-fin-annee`;

  constructor(private http: HttpClient) {}

  findEnAttente(anneeScolaireId: string, options?: { page?: number; size?: number }): Observable<Page<DecisionFinAnneeDto>> {
    const params = new HttpParams()
      .set('anneeScolaireId', anneeScolaireId)
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    return this.http.get<Page<DecisionFinAnneeDto>>(`${this.base}/en-attente`, { params });
  }

  findById(id: string): Observable<DecisionFinAnneeDto> {
    return this.http.get<DecisionFinAnneeDto>(`${this.base}/${id}`);
  }

  /** Suggestion automatique (statut EN_ATTENTE) ; ne change rien à la scolarité de l'élève. */
  proposer(eleveId: string, anneeScolaireId: string): Observable<DecisionFinAnneeDto> {
    const params = new HttpParams().set('eleveId', eleveId).set('anneeScolaireId', anneeScolaireId);
    return this.http.post<DecisionFinAnneeDto>(`${this.base}/proposer`, {}, { params });
  }

  /**
   * Validation explicite par l'administration - seule action qui fait réellement
   * basculer l'élève (passage/redoublement/sortie). niveauValideId est requis pour
   * PASSAGE et REDOUBLEMENT, sans objet pour SORTIE.
   */
  valider(id: string, utilisateurValidateurId: string, niveauValideId?: string, typeDecision?: TypeDecision): Observable<DecisionFinAnneeDto> {
    let params = new HttpParams().set('utilisateurValidateurId', utilisateurValidateurId);
    if (niveauValideId) params = params.set('niveauValideId', niveauValideId);
    if (typeDecision) params = params.set('typeDecision', typeDecision);
    return this.http.post<DecisionFinAnneeDto>(`${this.base}/${id}/valider`, {}, { params });
  }

  /** Campagne de réinscription (INS-04) : élèves validés (passage/redoublement) sans inscription pour cette année. */
  findAReinscrire(anneeScolaireActiveId: string): Observable<DecisionFinAnneeDto[]> {
    const params = new HttpParams().set('anneeScolaireActiveId', anneeScolaireActiveId);
    return this.http.get<DecisionFinAnneeDto[]>(`${this.base}/a-reinscrire`, { params });
  }

  /** Campagne de fin d'année (INS-09) : propose automatiquement une décision pour toute la classe. */
  proposerPourClasse(classeId: string, anneeScolaireId: string): Observable<DecisionFinAnneeDto[]> {
    const params = new HttpParams().set('classeId', classeId).set('anneeScolaireId', anneeScolaireId);
    return this.http.post<DecisionFinAnneeDto[]>(`${this.base}/proposer-masse`, {}, { params });
  }
}
