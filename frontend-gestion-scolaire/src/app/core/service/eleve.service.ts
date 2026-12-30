import { Injectable } from '@angular/core';
import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Observable, catchError, switchMap, throwError } from 'rxjs';
import { environment } from '../../../environments/environment';
import { EleveDto, RechercheDoublonDto, RessemblanceDto, SanteEleveDto } from '../models/api/eleve.model';
import { confirmer } from '../formulaire/confirmation';
import { alleger } from '../formulaire/fichiers';
import { Page } from '../models/api/page.model';
import { StatutScolarite } from '../models/api/enums';

@Injectable({ providedIn: 'root' })
export class EleveService {
  private readonly base = `${environment.apiUrl}/eleves`;

  constructor(private http: HttpClient) {}

  findAll(options?: { statut?: StatutScolarite; q?: string; page?: number; size?: number; sort?: string }): Observable<Page<EleveDto>> {
    let params = new HttpParams()
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 20);
    if (options?.statut) params = params.set('statut', options.statut);
    if (options?.q) params = params.set('q', options.q);
    if (options?.sort) params = params.set('sort', options.sort);
    return this.http.get<Page<EleveDto>>(this.base, { params });
  }

  findById(id: string): Observable<EleveDto> {
    return this.http.get<EleveDto>(`${this.base}/${id}`);
  }

  /** Dossier élève du compte ÉLÈVE actuellement connecté - cf. COM-03. */
  moi(): Observable<EleveDto> {
    return this.http.get<EleveDto>(`${this.base}/moi`);
  }

  create(eleve: Partial<EleveDto>): Observable<EleveDto> {
    return this.http.post<EleveDto>(this.base, eleve);
  }

  update(id: string, eleve: Partial<EleveDto>): Observable<EleveDto> {
    return this.http.put<EleveDto>(`${this.base}/${id}`, eleve);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  /** Le serveur contrôle le visage et recadre. S'il refuse, la personne peut garder sa photo ; si elle renonce, rien n'est émis. */
  uploaderPhoto(id: string, fichier: File): Observable<EleveDto> {
    return alleger(fichier).pipe(
      switchMap((f) =>
        this.envoyerPhoto(id, f, false).pipe(
          catchError((e: Error) =>
            (e.cause as HttpErrorResponse | undefined)?.status === 422
              ? confirmer('Cette photo ne convient pas', 'La garder quand même', e.message).pipe(switchMap(() => this.envoyerPhoto(id, f, true)))
              : throwError(() => e)
          )
        )
      )
    );
  }

  private envoyerPhoto(id: string, fichier: File, forcer: boolean): Observable<EleveDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<EleveDto>(`${this.base}/${id}/photo`, formData, { params: { forcer } });
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de <img src> direct). */
  obtenirPhoto(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/photo`, { responseType: 'blob' });
  }

  /** Élèves déjà enregistrés qui ressemblent à celui-ci, même avec une autre orthographe - cf. INS-05. */
  chercherDoublons(recherche: RechercheDoublonDto): Observable<RessemblanceDto[]> {
    return this.http.post<RessemblanceDto[]>(`${this.base}/doublons`, recherche);
  }

  /** Même recherche pour toutes les lignes d'un fichier, dans leur ordre. */
  chercherDoublonsLot(recherches: RechercheDoublonDto[]): Observable<RessemblanceDto[][]> {
    return this.http.post<RessemblanceDto[][]>(`${this.base}/doublons/lot`, { recherches });
  }

  sante(id: string): Observable<SanteEleveDto> {
    return this.http.get<SanteEleveDto>(`${this.base}/${id}/sante`);
  }

  enregistrerSante(id: string, sante: SanteEleveDto): Observable<SanteEleveDto> {
    return this.http.put<SanteEleveDto>(`${this.base}/${id}/sante`, sante);
  }
}
