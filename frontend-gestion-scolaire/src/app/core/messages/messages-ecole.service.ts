import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Page } from '../models/api/page.model';
import {
  AnnonceEcoleDto, AnnonceSaisieDto, CanalMessageFamille, EstimationMessagesDto, EtatMessagesDto, MesMessagesDto, MessageFamilleDto, ModeleMessageDto, NumeroAVerifierDto, ReglageMessagesDto, RendezVousDto, RendezVousSaisiDto,
  StatutMessageFamille, StatutRendezVous, TypeMessageFamille,
} from './messages-ecole.model';

export interface FiltreMessages { type?: TypeMessageFamille | ''; canal?: CanalMessageFamille | ''; statut?: StatutMessageFamille | ''; annonceId?: string; q?: string; page?: number }

/** Messages aux familles, annonces et rendez-vous d'une école. */
@Injectable({ providedIn: 'root' })
export class MessagesEcoleService {
  private readonly http = inject(HttpClient);
  private readonly messages = `${environment.apiUrl}/messages-ecole`;
  private readonly rdv = `${environment.apiUrl}/rendez-vous`;
  private readonly reglages = `${environment.apiUrl}/reglage-messages`;
  private readonly famille = `${environment.apiUrl}/espace-eleve`;

  lister(filtre: FiltreMessages): Observable<Page<MessageFamilleDto>> {
    return this.http.get<Page<MessageFamilleDto>>(this.messages, { params: Object.fromEntries(Object.entries(filtre).filter(([, v]) => v !== '' && v !== undefined)) });
  }

  annonces(page: number): Observable<Page<AnnonceEcoleDto>> {
    return this.http.get<Page<AnnonceEcoleDto>>(`${this.messages}/annonces`, { params: { page } });
  }

  estimer(annonce: AnnonceSaisieDto): Observable<EstimationMessagesDto> {
    return this.http.post<EstimationMessagesDto>(`${this.messages}/annonces/estimation`, annonce);
  }

  annoncer(annonce: AnnonceSaisieDto): Observable<AnnonceEcoleDto> {
    return this.http.post<AnnonceEcoleDto>(`${this.messages}/annonces`, annonce);
  }

  numeros(): Observable<NumeroAVerifierDto[]> {
    return this.http.get<NumeroAVerifierDto[]>(`${this.messages}/numeros`);
  }

  numeroBon(tuteurId: string): Observable<void> {
    return this.http.post<void>(`${this.messages}/numeros/${tuteurId}/bon`, null);
  }

  // --- Rendez-vous ---

  rendezVous(du: string, au: string): Observable<RendezVousDto[]> {
    return this.http.get<RendezVousDto[]>(this.rdv, { params: { du, au } });
  }

  proposer(rendezVous: RendezVousSaisiDto): Observable<{ familles: number }> {
    return this.http.post<{ familles: number }>(this.rdv, rendezVous);
  }

  suivre(id: string, suite: { statut?: StatutRendezVous; dateHeure?: string; reponse?: string }): Observable<RendezVousDto> {
    return this.http.post<RendezVousDto>(`${this.rdv}/${id}`, suite);
  }

  // --- Réglages, à la direction ---

  etat(): Observable<EtatMessagesDto> {
    return this.http.get<EtatMessagesDto>(this.reglages);
  }

  regler(reglage: ReglageMessagesDto): Observable<EtatMessagesDto> {
    return this.http.put<EtatMessagesDto>(this.reglages, reglage);
  }

  demanderLesAccords(): Observable<{ familles: number }> {
    return this.http.post<{ familles: number }>(`${this.reglages}/accords`, null);
  }

  modeles(): Observable<ModeleMessageDto[]> {
    return this.http.get<ModeleMessageDto[]>(`${this.reglages}/modeles`);
  }

  ecrire(type: TypeMessageFamille, texte: string, whatsappNom: string | null): Observable<void> {
    return this.http.put<void>(`${this.reglages}/modeles/${type}`, { texte, whatsappNom: whatsappNom || null });
  }

  voix(type: TypeMessageFamille, langue: string): Observable<Blob> {
    return this.http.get(`${this.reglages}/modeles/${type}/voix`, { params: { langue }, responseType: 'blob' });
  }

  enregistrerVoix(type: TypeMessageFamille, langue: string, fichier: File): Observable<void> {
    const envoi = new FormData();
    envoi.append('fichier', fichier);
    return this.http.post<void>(`${this.reglages}/modeles/${type}/voix`, envoi, { params: { langue } });
  }

  retirerVoix(type: TypeMessageFamille, langue: string): Observable<void> {
    return this.http.delete<void>(`${this.reglages}/modeles/${type}/voix`, { params: { langue } });
  }

  // --- Famille ---

  lesMiens(page: number): Observable<MesMessagesDto> {
    return this.http.get<MesMessagesDto>(`${this.famille}/messages`, { params: { page } });
  }

  ecouter(type: TypeMessageFamille): Observable<Blob> {
    return this.http.get(`${this.famille}/messages/voix/${type}`, { responseType: 'blob' });
  }

  whatsapp(accepte: boolean): Observable<void> {
    return this.http.post<void>(`${this.famille}/messages/whatsapp`, { accepte });
  }

  mesRendezVous(): Observable<RendezVousDto[]> {
    return this.http.get<RendezVousDto[]>(`${this.famille}/rendez-vous`);
  }

  demander(eleveId: string, dateHeure: string, objet: string): Observable<RendezVousDto> {
    return this.http.post<RendezVousDto>(`${this.famille}/rendez-vous`, { eleveId, dateHeure, objet });
  }

  repondre(id: string, accepte: boolean, reponse: string | null = null): Observable<RendezVousDto> {
    return this.http.post<RendezVousDto>(`${this.famille}/rendez-vous/${id}/reponse`, { accepte, reponse });
  }
}
