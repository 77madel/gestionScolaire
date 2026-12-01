import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { SauvegardeDto } from '../models/api/sauvegarde.model';

@Injectable({ providedIn: 'root' })
export class SauvegardeService {
  private readonly base = `${environment.apiUrl}/sauvegardes`;

  constructor(private http: HttpClient) {}

  lister(): Observable<SauvegardeDto[]> {
    return this.http.get<SauvegardeDto[]>(this.base);
  }

  /** Déclenche une sauvegarde immédiate (appel synchrone, peut prendre quelques secondes). */
  declencher(): Observable<SauvegardeDto> {
    return this.http.post<SauvegardeDto>(this.base, {});
  }

  telecharger(sauvegarde: SauvegardeDto): void {
    this.http.get(`${this.base}/${sauvegarde.nomFichier}/telecharger`, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = sauvegarde.nomFichier;
        lien.click();
        window.URL.revokeObjectURL(url);
      },
    });
  }
}
