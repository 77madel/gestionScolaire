import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { StatistiquesPlateformeDto } from '../models/api/statistiques-plateforme.model';

/** Chiffres de la plateforme ; ceux d'une école sont dans PilotageEcoleService. */
@Injectable({ providedIn: 'root' })
export class StatistiqueService {
  private readonly base = `${environment.apiUrl}/statistiques`;

  constructor(private http: HttpClient) {}

  /** Agrégats tous établissements confondus - vue plateforme réservée au SUPER_ADMIN. */
  plateforme(): Observable<StatistiquesPlateformeDto> {
    return this.http.get<StatistiquesPlateformeDto>(`${this.base}/plateforme`);
  }
}
