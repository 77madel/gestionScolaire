import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DevoirDto } from '../models/api/devoir.model';

/** CRUD administration/enseignant (/api/devoirs) - un enseignant ne gère que ses propres devoirs. */
@Injectable({ providedIn: 'root' })
export class DevoirService {
  private readonly base = `${environment.apiUrl}/devoirs`;

  constructor(private http: HttpClient) {}

  findById(id: string): Observable<DevoirDto> {
    return this.http.get<DevoirDto>(`${this.base}/${id}`);
  }

  findByEnseignant(enseignantId: string): Observable<DevoirDto[]> {
    return this.http.get<DevoirDto[]>(`${this.base}/enseignant/${enseignantId}`);
  }

  create(params: {
    titre: string; consignes?: string; matiereId: string; classeId: string; enseignantId: string;
    anneeScolaireId: string; dateLimite?: string; fichier?: File;
  }): Observable<DevoirDto> {
    return this.http.post<DevoirDto>(this.base, this.versFormData(params));
  }

  update(id: string, params: {
    titre: string; consignes?: string; matiereId: string; classeId: string; enseignantId: string;
    anneeScolaireId: string; dateLimite?: string; fichier?: File;
  }): Observable<DevoirDto> {
    return this.http.put<DevoirDto>(`${this.base}/${id}`, this.versFormData(params));
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  private versFormData(params: {
    titre: string; consignes?: string; matiereId: string; classeId: string; enseignantId: string;
    anneeScolaireId: string; dateLimite?: string; fichier?: File;
  }): FormData {
    const form = new FormData();
    form.append('titre', params.titre);
    if (params.consignes) form.append('consignes', params.consignes);
    form.append('matiereId', params.matiereId);
    form.append('classeId', params.classeId);
    form.append('enseignantId', params.enseignantId);
    form.append('anneeScolaireId', params.anneeScolaireId);
    if (params.dateLimite) form.append('dateLimite', params.dateLimite);
    if (params.fichier) form.append('fichier', params.fichier);
    return form;
  }
}
