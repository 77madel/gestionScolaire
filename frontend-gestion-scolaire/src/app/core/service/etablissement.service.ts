import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ProfilEtablissement, ProfilEtablissementDto } from '../models/api/profil.model';
import { EtablissementAnnuaireDto, EtablissementCreationDto, EtablissementDto, EtablissementResumeDto, VitrineConfigDto } from '../models/api/etablissement.model';

@Injectable({ providedIn: 'root' })
export class EtablissementService {
  private readonly base = `${environment.apiUrl}/etablissement`;

  constructor(private http: HttpClient) {}

  getConfiguration(): Observable<EtablissementDto> {
    return this.http.get<EtablissementDto>(this.base);
  }

  /** Profil de l'établissement connecté et cycles qu'il autorise. */
  profil(): Observable<ProfilEtablissementDto> {
    return this.http.get<ProfilEtablissementDto>(`${this.base}/profil`);
  }

  /** Vue plateforme (SUPER_ADMIN) : tous les établissements. */
  listerTous(): Observable<EtablissementResumeDto[]> {
    return this.http.get<EtablissementResumeDto[]>(`${this.base}/tous`);
  }

  /** Annuaire minimal (id + nom) des autres établissements actifs - pour choisir une destination de transfert. */
  annuaire(eleveId?: string): Observable<EtablissementAnnuaireDto[]> {
    // Avec un élève : seulement les établissements qui accueillent son cycle (destinations de transfert).
    const options = eleveId ? { params: { eleveId } } : {};
    return this.http.get<EtablissementAnnuaireDto[]>(`${this.base}/annuaire`, options);
  }

  /** Inscrit un nouvel établissement et son premier compte administrateur (réservé SUPER_ADMIN). */
  creerAvecAdmin(dto: EtablissementCreationDto): Observable<EtablissementDto> {
    return this.http.post<EtablissementDto>(`${this.base}/creer-avec-admin`, dto);
  }

  activer(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/activer`, {});
  }

  desactiver(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/desactiver`, {});
  }

  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  /** Détail d'un établissement quelconque (SUPER_ADMIN), pour l'écran plateforme de modification. */
  trouverPourPlateforme(id: string): Observable<EtablissementDto> {
    return this.http.get<EtablissementDto>(`${this.base}/plateforme/${id}`);
  }

  /** Change le profil (SUPER_ADMIN) - refusé par le serveur dès qu'une inscription existe. */
  changerProfil(id: string, profil: ProfilEtablissement): Observable<ProfilEtablissementDto> {
    return this.http.put<ProfilEtablissementDto>(`${this.base}/${id}/profil`, { profil });
  }

  update(id: string, dto: EtablissementDto): Observable<EtablissementDto> {
    return this.http.put<EtablissementDto>(`${this.base}/${id}`, dto);
  }

  /** Écran "Site vitrine" - accessible ADMIN+SECRETARIAT, contrairement à update() ci-dessus. */
  mettreAJourVitrine(id: string, dto: VitrineConfigDto): Observable<EtablissementDto> {
    return this.http.put<EtablissementDto>(`${this.base}/${id}/vitrine`, dto);
  }

  uploaderLogo(id: string, fichier: File): Observable<EtablissementDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<EtablissementDto>(`${this.base}/${id}/logo`, formData);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de <img src> direct). */
  obtenirLogo(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/logo`, { responseType: 'blob' });
  }

  uploaderMaquetteBulletin(id: string, fichier: File): Observable<EtablissementDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<EtablissementDto>(`${this.base}/${id}/maquette-bulletin`, formData);
  }

  obtenirMaquetteBulletin(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/maquette-bulletin`, { responseType: 'blob' });
  }
}
