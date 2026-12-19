import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  EcueLmd,
  LigneNoteLmd,
  ParametresLmd,
  ParcoursLmd,
  ProgressionLmd,
  ReleveLmd,
  ResultatEtudiantLmd,
  SemestreLmd,
  SessionExamen,
  UeLmd,
} from '../models/api/lmd.model';

/** Module université (routes absentes, 404, hors d'un établissement universitaire). */
@Injectable({ providedIn: 'root' })
export class LmdService {
  private readonly base = `${environment.apiUrl}/lmd`;

  constructor(private http: HttpClient) {}

  parametres(): Observable<ParametresLmd> {
    return this.http.get<ParametresLmd>(`${this.base}/parametres`);
  }

  enregistrerParametres(p: ParametresLmd): Observable<ParametresLmd> {
    return this.http.put<ParametresLmd>(`${this.base}/parametres`, p);
  }

  parcours(): Observable<ParcoursLmd[]> {
    return this.http.get<ParcoursLmd[]>(`${this.base}/parcours`);
  }

  creerParcours(p: { domaine: string; mention: string; libelle: string; groupeIds: string[] }): Observable<ParcoursLmd> {
    return this.http.post<ParcoursLmd>(`${this.base}/parcours`, p);
  }

  supprimerParcours(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/parcours/${id}`);
  }

  offre(parcoursId: string): Observable<SemestreLmd[]> {
    return this.http.get<SemestreLmd[]>(`${this.base}/parcours/${parcoursId}/semestres`);
  }

  creerSemestre(s: { parcoursId: string; niveauId: string; numero: number }): Observable<SemestreLmd> {
    return this.http.post<SemestreLmd>(`${this.base}/semestres`, s);
  }

  supprimerSemestre(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/semestres/${id}`);
  }

  creerUe(ue: { semestreId: string; code: string; libelle: string; credits: number }): Observable<UeLmd> {
    return this.http.post<UeLmd>(`${this.base}/ue`, ue);
  }

  supprimerUe(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/ue/${id}`);
  }

  creerEcue(e: { ueId: string; libelle: string; coefficient: number }): Observable<EcueLmd> {
    return this.http.post<EcueLmd>(`${this.base}/ecue`, e);
  }

  supprimerEcue(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/ecue/${id}`);
  }

  grille(ecueId: string, anneeScolaireId: string, session: SessionExamen): Observable<LigneNoteLmd[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId).set('session', session);
    return this.http.get<LigneNoteLmd[]>(`${this.base}/ecue/${ecueId}/notes`, { params });
  }

  saisirNote(n: { ecueId: string; eleveId: string; anneeScolaireId: string; session: SessionExamen; valeur: number }): Observable<LigneNoteLmd> {
    return this.http.put<LigneNoteLmd>(`${this.base}/notes`, n);
  }

  resultats(semestreId: string, anneeScolaireId: string): Observable<ResultatEtudiantLmd[]> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<ResultatEtudiantLmd[]>(`${this.base}/semestres/${semestreId}/resultats`, { params });
  }

  releve(semestreId: string, anneeScolaireId: string, eleveId: string): Observable<ReleveLmd> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId).set('eleveId', eleveId);
    return this.http.get<ReleveLmd>(`${this.base}/semestres/${semestreId}/releve`, { params });
  }

  progression(parcoursId: string, niveauId: string, anneeScolaireId: string): Observable<ProgressionLmd[]> {
    const params = new HttpParams().set('parcoursId', parcoursId).set('niveauId', niveauId).set('anneeScolaireId', anneeScolaireId);
    return this.http.get<ProgressionLmd[]>(`${this.base}/progression`, { params });
  }
}
