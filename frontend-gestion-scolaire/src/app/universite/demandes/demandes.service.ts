import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import { DemandeDto, DemandeSaisie, MesDemandesDto, ReglageDemandeDto } from './demandes.model';

/** API des demandes et réclamations des étudiants. */
@Injectable({ providedIn: 'root' })
export class DemandesService {
  private readonly base = `${environment.apiUrl}/universite/demandes`;
  private readonly miennes = `${environment.apiUrl}/universite/mes-demandes`;

  constructor(private http: HttpClient) {}

  // --- Étudiant ---

  mesDemandes(): Observable<MesDemandesDto> {
    return this.http.get<MesDemandesDto>(this.miennes);
  }

  deposer(s: DemandeSaisie): Observable<DemandeDto> {
    const corps = new FormData();
    corps.append('typeId', s.type?.id ?? '');
    corps.append('message', s.message);
    if (s.type?.nature === 'CONTESTATION') {
      corps.append('pvId', s.pvId ?? '');
      corps.append('ecId', s.ecId ?? '');
    }
    if (s.type?.nature === 'CHANGEMENT_FILIERE') corps.append('formationId', s.formationId ?? '');
    if (s.type?.nature === 'TRANSFERT') corps.append('etablissementAccueil', s.etablissementAccueil);
    if (s.fichier) corps.append('fichier', s.fichier);
    return this.http.post<DemandeDto>(this.miennes, corps);
  }

  retirer(id: string): Observable<DemandeDto> {
    return this.http.post<DemandeDto>(`${this.miennes}/${id}/retirer`, {});
  }

  // --- Services ---

  lister(): Observable<DemandeDto[]> {
    return this.http.get<DemandeDto[]>(this.base);
  }

  prendre(id: string): Observable<DemandeDto> {
    return this.http.post<DemandeDto>(`${this.base}/${id}/prendre`, {});
  }

  donnerAvis(id: string, favorable: boolean, commentaire: string): Observable<DemandeDto> {
    return this.http.post<DemandeDto>(`${this.base}/${id}/avis`, { favorable, commentaire });
  }

  decider(id: string, acceptee: boolean, reponse: string, fichier: File | null): Observable<DemandeDto> {
    const corps = new FormData();
    corps.append('acceptee', String(acceptee));
    corps.append('reponse', reponse);
    if (fichier) corps.append('fichier', fichier);
    return this.http.post<DemandeDto>(`${this.base}/${id}/decision`, corps);
  }

  reglage(): Observable<ReglageDemandeDto> {
    return this.http.get<ReglageDemandeDto>(`${this.base}/reglage`);
  }

  regler(reglage: ReglageDemandeDto): Observable<ReglageDemandeDto> {
    return this.http.put<ReglageDemandeDto>(`${this.base}/reglage`, reglage);
  }

  /** Document joint par l'étudiant, ou celui de la réponse. */
  telecharger(d: DemandeDto, lequel: 'fichier' | 'reponse', mienne: boolean): void {
    telecharger(this.http.get(`${mienne ? this.miennes : this.base}/${d.id}/${lequel}`, { responseType: 'blob' }),
      (lequel === 'fichier' ? d.nomFichier : d.nomReponse) ?? 'document');
  }
}
