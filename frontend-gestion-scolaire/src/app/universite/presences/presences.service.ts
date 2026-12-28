import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import {
  AppelSaisieDto,
  AssiduiteSemestreDto,
  FeuilleAppelDto,
  JustificatifDto,
  JustificatifSaisie,
  MesAbsencesDto,
  ReglagePresenceDto,
  SeanceAppelDto,
} from './presences.model';

/** API de l'appel, de l'assiduité et des justificatifs. */
@Injectable({ providedIn: 'root' })
export class PresencesService {
  private readonly base = `${environment.apiUrl}/universite/presences`;
  private readonly miennes = `${environment.apiUrl}/universite/mes-absences`;

  constructor(private http: HttpClient) {}

  seances(jour: string): Observable<SeanceAppelDto[]> {
    return this.http.get<SeanceAppelDto[]>(`${this.base}/seances`, { params: { jour } });
  }

  feuille(seanceId: string): Observable<FeuilleAppelDto> {
    return this.http.get<FeuilleAppelDto>(`${this.base}/seances/${seanceId}`);
  }

  enregistrer(seanceId: string, saisie: AppelSaisieDto): Observable<FeuilleAppelDto> {
    return this.http.put<FeuilleAppelDto>(`${this.base}/seances/${seanceId}`, saisie);
  }

  effacer(seanceId: string, motif: string): Observable<void> {
    return this.http.post<void>(`${this.base}/seances/${seanceId}/effacer`, { motif });
  }

  imprimer(seanceId: string, jour: string): void {
    telecharger(this.http.get(`${this.base}/seances/${seanceId}/emargement`, { responseType: 'blob' }), `emargement-${jour}.pdf`);
  }

  assiduite(annee: string, formation: string, semestre: number): Observable<AssiduiteSemestreDto> {
    return this.http.get<AssiduiteSemestreDto>(`${this.base}/assiduite`, { params: { annee, formation, semestre } });
  }

  regler(reglage: ReglagePresenceDto): Observable<ReglagePresenceDto> {
    return this.http.put<ReglagePresenceDto>(`${this.base}/reglage`, reglage);
  }

  justificatifs(): Observable<JustificatifDto[]> {
    return this.http.get<JustificatifDto[]>(`${this.base}/justificatifs`);
  }

  decider(id: string, accepte: boolean, motif: string | null): Observable<JustificatifDto> {
    return this.http.post<JustificatifDto>(`${this.base}/justificatifs/${id}/decision`, { accepte, motif });
  }

  mesAbsences(): Observable<MesAbsencesDto> {
    return this.http.get<MesAbsencesDto>(this.miennes);
  }

  /** Au guichet avec un matricule, sinon par l'étudiant connecté. */
  deposer(saisie: JustificatifSaisie): Observable<JustificatifDto> {
    const corps = new FormData();
    if (saisie.matricule) corps.append('matricule', saisie.matricule);
    corps.append('debut', saisie.debut);
    corps.append('fin', saisie.fin);
    corps.append('motif', saisie.motif);
    if (saisie.fichier) corps.append('fichier', saisie.fichier);
    return this.http.post<JustificatifDto>(`${saisie.matricule ? this.base : this.miennes}/justificatifs`, corps);
  }

  telechargerJustificatif(j: JustificatifDto, mien: boolean): void {
    telecharger(this.http.get(`${mien ? this.miennes : this.base}/justificatifs/${j.id}/fichier`, { responseType: 'blob' }), j.nomFichier ?? 'justificatif');
  }
}
