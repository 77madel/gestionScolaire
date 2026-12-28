import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AnnonceSaisieDto,
  AnnonceUniversiteDto,
  ApercuAnnonceDto,
  ApercuDto,
  FiltreMessages,
  MessagesDto,
  ModeleDto,
  ModeleSaisieDto,
  ReglageMessageDto,
  RenvoiResultatDto,
  ResumeMessagesDto,
  TypeMessage,
} from './messages.model';

/** API des annonces, des messages envoyés et de leurs modèles. */
@Injectable({ providedIn: 'root' })
export class MessagesService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient) {}

  messages(filtre: FiltreMessages, page: number): Observable<MessagesDto> {
    const remplis = Object.fromEntries(Object.entries(filtre).filter(([, v]) => v));
    return this.http.get<MessagesDto>(`${this.base}/messages`, { params: { ...remplis, page } });
  }

  resume(): Observable<ResumeMessagesDto> {
    return this.http.get<ResumeMessagesDto>(`${this.base}/messages/resume`);
  }

  renvoyer(ids: string[]): Observable<RenvoiResultatDto> {
    return this.http.post<RenvoiResultatDto>(`${this.base}/messages/renvoi`, { ids });
  }

  // --- Modèles et limite de SMS, par la direction ---

  modeles(): Observable<ModeleDto[]> {
    return this.http.get<ModeleDto[]>(`${this.base}/messagerie/modeles`);
  }

  enregistrer(type: TypeMessage, modele: ModeleSaisieDto): Observable<ModeleDto> {
    return this.http.put<ModeleDto>(`${this.base}/messagerie/modeles/${type}`, modele);
  }

  retablir(type: TypeMessage): Observable<ModeleDto> {
    return this.http.delete<ModeleDto>(`${this.base}/messagerie/modeles/${type}`);
  }

  apercu(type: TypeMessage, modele: ModeleSaisieDto): Observable<ApercuDto> {
    return this.http.post<ApercuDto>(`${this.base}/messagerie/modeles/${type}/apercu`, modele);
  }

  reglage(): Observable<ReglageMessageDto> {
    return this.http.get<ReglageMessageDto>(`${this.base}/messagerie/reglage`);
  }

  regler(reglage: ReglageMessageDto): Observable<ReglageMessageDto> {
    return this.http.put<ReglageMessageDto>(`${this.base}/messagerie/reglage`, reglage);
  }

  // --- Annonces ---

  annonces(annee: string): Observable<AnnonceUniversiteDto[]> {
    return this.http.get<AnnonceUniversiteDto[]>(`${this.base}/annonces`, { params: { annee } });
  }

  apercuAnnonce(annonce: AnnonceSaisieDto): Observable<ApercuAnnonceDto> {
    return this.http.post<ApercuAnnonceDto>(`${this.base}/annonces/apercu`, annonce);
  }

  publier(annonce: AnnonceSaisieDto): Observable<AnnonceUniversiteDto> {
    return this.http.post<AnnonceUniversiteDto>(`${this.base}/annonces`, annonce);
  }

  retirer(id: string): Observable<AnnonceUniversiteDto> {
    return this.http.post<AnnonceUniversiteDto>(`${this.base}/annonces/${id}/retirer`, null);
  }
}
