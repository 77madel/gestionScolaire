import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { EmplacementImageVitrine, VitrinePubliqueDto } from '../models/api/vitrine.model';

/** Lecture publique (sans authentification) du site vitrine d'un établissement - cf.
 * VitrinePubliqueController côté backend. Jamais de CRUD ici, uniquement de la lecture. */
@Injectable({ providedIn: 'root' })
export class VitrinePubliqueService {
  private readonly base = `${environment.apiUrl}/public/vitrine`;

  constructor(private http: HttpClient) {}

  obtenir(etablissementId: string): Observable<VitrinePubliqueDto> {
    return this.http.get<VitrinePubliqueDto>(`${this.base}/${etablissementId}`);
  }

  urlLogo(etablissementId: string): string {
    return `${this.base}/${etablissementId}/logo`;
  }

  /** Le chemin (qui change à chaque nouvelle photo) sert de clé de cache. */
  urlImage(etablissementId: string, emplacement: EmplacementImageVitrine, chemin: string): string {
    return `${this.base}/${etablissementId}/images/${emplacement}?v=${encodeURIComponent(chemin)}`;
  }

  urlPhotoAccueil(photo: { id: string; chemin: string }): string {
    return `${this.base}/photos-accueil/${photo.id}?v=${encodeURIComponent(photo.chemin)}`;
  }

  urlPhotoMembreEquipe(id: string): string {
    return `${this.base}/equipe/${id}/photo`;
  }

  urlPhotoTemoignage(id: string): string {
    return `${this.base}/temoignages/${id}/photo`;
  }

  urlLogoPartenaire(id: string): string {
    return `${this.base}/partenaires/${id}/logo`;
  }
}
