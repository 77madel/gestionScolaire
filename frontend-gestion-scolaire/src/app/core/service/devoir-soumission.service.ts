import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DevoirSoumissionDto } from '../models/api/devoir.model';

/** Vue enseignant des soumissions d'un devoir, et correction (note/appréciation/fichier corrigé). */
@Injectable({ providedIn: 'root' })
export class DevoirSoumissionService {
  private readonly base = `${environment.apiUrl}/devoir-soumissions`;

  constructor(private http: HttpClient) {}

  findByDevoir(devoirId: string): Observable<DevoirSoumissionDto[]> {
    return this.http.get<DevoirSoumissionDto[]>(`${this.base}/devoir/${devoirId}`);
  }

  corriger(id: string, note: number | null, appreciation: string, fichier?: File): Observable<DevoirSoumissionDto> {
    const form = new FormData();
    if (note != null) form.append('note', String(note));
    if (appreciation) form.append('appreciation', appreciation);
    if (fichier) form.append('fichier', fichier);
    return this.http.post<DevoirSoumissionDto>(`${this.base}/${id}/corriger`, form);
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

  voirReponse(soumission: DevoirSoumissionDto): void {
    this.ouvrirOuTelecharger(`${this.base}/${soumission.id}/fichier-reponse`, soumission.nomFichierReponse ?? 'reponse', false);
  }

  telechargerReponse(soumission: DevoirSoumissionDto): void {
    this.ouvrirOuTelecharger(`${this.base}/${soumission.id}/fichier-reponse`, soumission.nomFichierReponse ?? 'reponse', true);
  }
}
