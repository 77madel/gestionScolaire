import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import { AxeDto, DomaineStatistique, ModeleEtatDto, ReglageStatistiqueDto, StatistiqueDto } from './statistiques.model';

/** API des tableaux de bord et des états statistiques. */
@Injectable({ providedIn: 'root' })
export class StatistiquesService {
  private readonly base = `${environment.apiUrl}/universite/statistiques`;

  constructor(private http: HttpClient) {}

  /** periode : seulement pour les salles. */
  domaine(domaine: DomaineStatistique, annee: string, periode: Record<string, string>): Observable<StatistiqueDto> {
    return this.http.get<StatistiqueDto>(`${this.base}/domaines/${domaine}`, { params: { annee, ...periode } });
  }

  exporter(domaine: DomaineStatistique, annee: string, periode: Record<string, string>, classeur: boolean): void {
    this.telecharger(`${this.base}/domaines/${domaine}/export`, { annee, ...periode }, `statistiques-${domaine.toLowerCase()}`, classeur);
  }

  reglage(): Observable<ReglageStatistiqueDto> {
    return this.http.get<ReglageStatistiqueDto>(`${this.base}/reglage`);
  }

  regler(reglage: ReglageStatistiqueDto): Observable<ReglageStatistiqueDto> {
    return this.http.put<ReglageStatistiqueDto>(`${this.base}/reglage`, reglage);
  }

  // --- États de la tutelle ---

  axes(): Observable<AxeDto[]> {
    return this.http.get<AxeDto[]>(`${this.base}/axes`);
  }

  etats(): Observable<ModeleEtatDto[]> {
    return this.http.get<ModeleEtatDto[]>(`${this.base}/etats`);
  }

  enregistrerEtat(etat: ModeleEtatDto): Observable<ModeleEtatDto> {
    return etat.id ? this.http.put<ModeleEtatDto>(`${this.base}/etats/${etat.id}`, etat) : this.http.post<ModeleEtatDto>(`${this.base}/etats`, etat);
  }

  supprimerEtat(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/etats/${id}`);
  }

  etat(id: string, annee: string): Observable<StatistiqueDto> {
    return this.http.get<StatistiqueDto>(`${this.base}/etats/${id}`, { params: { annee } });
  }

  exporterEtat(id: string, annee: string, classeur: boolean): void {
    this.telecharger(`${this.base}/etats/${id}/export`, { annee }, 'etat-statistique', classeur);
  }

  private telecharger(url: string, params: Record<string, string>, nom: string, classeur: boolean): void {
    telecharger(this.http.get(url, { responseType: 'blob', params: { ...params, classeur } }), `${nom}.${classeur ? 'xlsx' : 'pdf'}`);
  }
}
