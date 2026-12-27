import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AvisDto, EnqueteDto, EnqueteSaisieDto, MonEnqueteDto, ReglageEnqueteDto, ResultatsDto } from './avis.model';

/** API des avis anonymes des étudiants sur leurs cours. */
@Injectable({ providedIn: 'root' })
export class AvisService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient) {}

  enquetes(annee: string): Observable<EnqueteDto[]> {
    return this.http.get<EnqueteDto[]>(`${this.base}/enquetes`, { params: { annee } });
  }

  creer(saisie: EnqueteSaisieDto): Observable<EnqueteDto> {
    return this.http.post<EnqueteDto>(`${this.base}/enquetes`, saisie);
  }

  resultats(id: string): Observable<ResultatsDto> {
    return this.http.get<ResultatsDto>(`${this.base}/enquetes/${id}`);
  }

  changerFin(id: string, fin: string): Observable<EnqueteDto> {
    return this.http.put<EnqueteDto>(`${this.base}/enquetes/${id}/fin`, { fin });
  }

  arreter(id: string): Observable<EnqueteDto> {
    return this.http.post<EnqueteDto>(`${this.base}/enquetes/${id}/arreter`, null);
  }

  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/enquetes/${id}`);
  }

  retirerCommentaire(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/enquetes/commentaires/${id}`);
  }

  reglage(): Observable<ReglageEnqueteDto> {
    return this.http.get<ReglageEnqueteDto>(`${this.base}/enquetes/reglage`);
  }

  regler(reglage: ReglageEnqueteDto): Observable<ReglageEnqueteDto> {
    return this.http.put<ReglageEnqueteDto>(`${this.base}/enquetes/reglage`, reglage);
  }

  recus(): Observable<ResultatsDto[]> {
    return this.http.get<ResultatsDto[]>(`${this.base}/avis-recus`);
  }

  aRemplir(): Observable<MonEnqueteDto[]> {
    return this.http.get<MonEnqueteDto[]>(`${this.base}/mes-avis`);
  }

  repondre(enquete: string, avis: AvisDto): Observable<void> {
    return this.http.post<void>(`${this.base}/mes-avis/${enquete}`, avis);
  }
}
