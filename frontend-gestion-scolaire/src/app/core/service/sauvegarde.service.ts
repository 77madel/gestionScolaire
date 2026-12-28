import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ExecutionSauvegarde, RestaurationResultat, SauvegardeDto } from '../models/api/sauvegarde.model';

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
    if (!sauvegarde.nomFichierBase) return;
    this.telechargerFichier(`${this.base}/${sauvegarde.nomFichierBase}/telecharger`, sauvegarde.nomFichierBase);
  }

  telechargerFichiers(sauvegarde: SauvegardeDto): void {
    if (!sauvegarde.nomFichierArchive) return;
    this.telechargerFichier(`${this.base}/${sauvegarde.nomFichierArchive}/telecharger-fichiers`, sauvegarde.nomFichierArchive);
  }

  private telechargerFichier(url: string, nomTelechargement: string): void {
    this.http.get(url, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const objectUrl = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = objectUrl;
        lien.download = nomTelechargement;
        lien.click();
        window.URL.revokeObjectURL(objectUrl);
      },
    });
  }

  tester(horodatage: string): Observable<ExecutionSauvegarde> {
    return this.http.post<ExecutionSauvegarde>(`${this.base}/${horodatage}/tester`, null);
  }

  /** Null s'il n'y en a pas encore eu. */
  dernierTest(): Observable<ExecutionSauvegarde | null> {
    return this.http.get<ExecutionSauvegarde | null>(`${this.base}/dernier-test`);
  }

  /** Écrase les données actuelles de tous les établissements (base partagée) - cf. BackupService.restaurer. */
  restaurer(horodatage: string, confirmation: string): Observable<RestaurationResultat> {
    return this.http.post<RestaurationResultat>(`${this.base}/${horodatage}/restaurer`, { confirmation });
  }
}
