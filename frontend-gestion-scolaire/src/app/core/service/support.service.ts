import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { SupportDto, TypeSupport } from '../models/api/cours.model';

/** CRUD administration/enseignant des supports d'un chapitre (fichier ou lien externe). */
@Injectable({ providedIn: 'root' })
export class SupportService {
  private readonly base = `${environment.apiUrl}/supports`;

  constructor(private http: HttpClient) {}

  findByChapitre(chapitreId: string): Observable<SupportDto[]> {
    return this.http.get<SupportDto[]>(`${this.base}/chapitre/${chapitreId}`);
  }

  ajouter(params: { chapitreId: string; titre: string; type: TypeSupport; fichier?: File; url?: string; ordre?: number }): Observable<SupportDto> {
    const form = new FormData();
    form.append('chapitreId', params.chapitreId);
    form.append('titre', params.titre);
    form.append('type', params.type);
    if (params.ordre != null) form.append('ordre', String(params.ordre));
    if (params.fichier) form.append('fichier', params.fichier);
    if (params.url) form.append('url', params.url);
    return this.http.post<SupportDto>(this.base, form);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }
}
