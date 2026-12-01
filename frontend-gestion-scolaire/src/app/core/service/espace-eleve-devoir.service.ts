import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DevoirEleveDto } from '../models/api/devoir.model';

/** Espace élève "Devoirs" - cf. EspaceEleveDevoirController côté backend. */
@Injectable({ providedIn: 'root' })
export class EspaceEleveDevoirService {
  private readonly base = `${environment.apiUrl}/espace-eleve/devoirs`;

  constructor(private http: HttpClient) {}

  findMesDevoirs(): Observable<DevoirEleveDto[]> {
    return this.http.get<DevoirEleveDto[]>(this.base);
  }

  soumettre(devoirId: string, fichier: File): Observable<DevoirEleveDto> {
    const form = new FormData();
    form.append('fichier', fichier);
    return this.http.post<DevoirEleveDto>(`${this.base}/${devoirId}/soumettre`, form);
  }

  private ouvrirOuTelecharger(url: string, nomFichier: string, forcerTelechargement: boolean): void {
    this.http.get(url, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const objectUrl = window.URL.createObjectURL(blob);
        if (forcerTelechargement) {
          const lien = document.createElement('a');
          lien.href = objectUrl;
          lien.download = nomFichier;
          lien.click();
          window.URL.revokeObjectURL(objectUrl);
        } else {
          window.open(objectUrl, '_blank', 'noopener');
        }
      },
    });
  }

  voirConsigne(devoir: DevoirEleveDto): void {
    this.ouvrirOuTelecharger(`${this.base}/${devoir.id}/fichier-consigne`, 'consignes', false);
  }

  telechargerConsigne(devoir: DevoirEleveDto): void {
    this.ouvrirOuTelecharger(`${this.base}/${devoir.id}/fichier-consigne`, 'consignes', true);
  }

  voirReponse(devoir: DevoirEleveDto): void {
    this.ouvrirOuTelecharger(`${this.base}/soumissions/${devoir.soumissionId}/fichier-reponse`, devoir.nomFichierReponse ?? 'reponse', false);
  }

  telechargerReponse(devoir: DevoirEleveDto): void {
    this.ouvrirOuTelecharger(`${this.base}/soumissions/${devoir.soumissionId}/fichier-reponse`, devoir.nomFichierReponse ?? 'reponse', true);
  }

  voirCorrige(devoir: DevoirEleveDto): void {
    this.ouvrirOuTelecharger(`${this.base}/soumissions/${devoir.soumissionId}/fichier-corrige`, 'corrige', false);
  }

  telechargerCorrige(devoir: DevoirEleveDto): void {
    this.ouvrirOuTelecharger(`${this.base}/soumissions/${devoir.soumissionId}/fichier-corrige`, 'corrige', true);
  }
}
