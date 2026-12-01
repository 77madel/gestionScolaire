import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CarteEleveDto } from '../models/api/carte-eleve.model';
import Swal from 'sweetalert2';

/**
 * L'endpoint PDF est protégé par JWT : un simple lien <a href> n'enverrait pas le
 * jeton. On récupère donc le fichier via HttpClient (l'intercepteur ajoute le
 * Bearer token) puis on déclenche le téléchargement via une URL blob locale.
 */
@Injectable({ providedIn: 'root' })
export class CarteEleveService {
  private readonly base = `${environment.apiUrl}/cartes-eleves`;

  constructor(private http: HttpClient) {}

  findById(id: string): Observable<CarteEleveDto> {
    return this.http.get<CarteEleveDto>(`${this.base}/${id}`);
  }

  historique(eleveId: string): Observable<CarteEleveDto[]> {
    return this.http.get<CarteEleveDto[]>(`${this.base}/eleve/${eleveId}/historique`);
  }

  derniereActive(eleveId: string, anneeScolaireId: string): Observable<CarteEleveDto> {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    return this.http.get<CarteEleveDto>(`${this.base}/eleve/${eleveId}/active`, { params });
  }

  annuler(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/annuler`, {});
  }

  /** Réémet une carte perdue/abîmée : annule l'ancienne et génère une nouvelle version - cf. CRT-06. */
  dupliquer(id: string): Observable<CarteEleveDto> {
    return this.http.post<CarteEleveDto>(`${this.base}/${id}/dupliquer`, {});
  }

  /** Récupère le PDF en mémoire (blob) pour en faire un aperçu avant impression/téléchargement. */
  previsualiser(carteId: string): Observable<Blob> {
    return this.http.get(`${this.base}/${carteId}/pdf`, { responseType: 'blob' });
  }

  telecharger(carteId: string, nomFichier: string): void {
    this.http.get(`${this.base}/${carteId}/pdf`, { responseType: 'blob' }).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = nomFichier;
        lien.click();
        window.URL.revokeObjectURL(url);
      },
      error: (err) => Swal.fire({
        icon: 'error',
        title: 'Téléchargement impossible',
        text: err?.message || "Impossible de télécharger la carte (le PDF n'a peut-être pas encore été généré).",
      }),
    });
  }
}
