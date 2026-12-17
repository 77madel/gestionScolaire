import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AtoutVitrineDto,
  CampusDto,
  ChiffreCleVitrineDto,
  EmplacementImageVitrine,
  FormationVitrineDto,
  MembreEquipeVitrineDto,
  PartenaireVitrineDto,
  PhotoAccueilVitrineDto,
  TemoignageVitrineDto,
} from '../models/api/vitrine.model';

/** Un seul service pour les 5 listes du site vitrine (cf. VitrineController côté backend) - ce
 * sont des CRUD sans logique métier propre, inutile de multiplier les services. */
@Injectable({ providedIn: 'root' })
export class VitrineService {
  private readonly base = `${environment.apiUrl}/vitrine`;

  constructor(private http: HttpClient) {}

  // --- Formations ---
  findAllFormations(): Observable<FormationVitrineDto[]> {
    return this.http.get<FormationVitrineDto[]>(`${this.base}/formations`);
  }
  createFormation(dto: Omit<FormationVitrineDto, 'id'>): Observable<FormationVitrineDto> {
    return this.http.post<FormationVitrineDto>(`${this.base}/formations`, dto);
  }
  updateFormation(id: string, dto: Omit<FormationVitrineDto, 'id'>): Observable<FormationVitrineDto> {
    return this.http.put<FormationVitrineDto>(`${this.base}/formations/${id}`, dto);
  }
  deleteFormation(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/formations/${id}`);
  }

  // --- Atouts ("Pourquoi nous choisir") ---
  findAllAtouts(): Observable<AtoutVitrineDto[]> {
    return this.http.get<AtoutVitrineDto[]>(`${this.base}/atouts`);
  }
  createAtout(dto: Omit<AtoutVitrineDto, 'id'>): Observable<AtoutVitrineDto> {
    return this.http.post<AtoutVitrineDto>(`${this.base}/atouts`, dto);
  }
  updateAtout(id: string, dto: Omit<AtoutVitrineDto, 'id'>): Observable<AtoutVitrineDto> {
    return this.http.put<AtoutVitrineDto>(`${this.base}/atouts/${id}`, dto);
  }
  deleteAtout(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/atouts/${id}`);
  }

  // --- Photos du site (établissement courant) ---
  uploaderImage(emplacement: EmplacementImageVitrine, fichier: File): Observable<{ chemin: string }> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<{ chemin: string }>(`${this.base}/images/${emplacement}`, formData);
  }
  supprimerImage(emplacement: EmplacementImageVitrine): Observable<void> {
    return this.http.delete<void>(`${this.base}/images/${emplacement}`);
  }

  // --- Diaporama du bandeau d'accueil ---
  findAllPhotosAccueil(): Observable<PhotoAccueilVitrineDto[]> {
    return this.http.get<PhotoAccueilVitrineDto[]>(`${this.base}/photos-accueil`);
  }
  ajouterPhotoAccueil(fichier: File): Observable<PhotoAccueilVitrineDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<PhotoAccueilVitrineDto>(`${this.base}/photos-accueil`, formData);
  }
  reordonnerPhotosAccueil(ids: string[]): Observable<PhotoAccueilVitrineDto[]> {
    return this.http.put<PhotoAccueilVitrineDto[]>(`${this.base}/photos-accueil/ordre`, ids);
  }
  deletePhotoAccueil(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/photos-accueil/${id}`);
  }

  // --- Campus ---
  findAllCampus(): Observable<CampusDto[]> {
    return this.http.get<CampusDto[]>(`${this.base}/campus`);
  }
  createCampus(dto: Omit<CampusDto, 'id'>): Observable<CampusDto> {
    return this.http.post<CampusDto>(`${this.base}/campus`, dto);
  }
  updateCampus(id: string, dto: Omit<CampusDto, 'id'>): Observable<CampusDto> {
    return this.http.put<CampusDto>(`${this.base}/campus/${id}`, dto);
  }
  deleteCampus(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/campus/${id}`);
  }

  // --- Chiffres clés ---
  findAllChiffresCles(): Observable<ChiffreCleVitrineDto[]> {
    return this.http.get<ChiffreCleVitrineDto[]>(`${this.base}/chiffres-cles`);
  }
  createChiffreCle(dto: Omit<ChiffreCleVitrineDto, 'id'>): Observable<ChiffreCleVitrineDto> {
    return this.http.post<ChiffreCleVitrineDto>(`${this.base}/chiffres-cles`, dto);
  }
  updateChiffreCle(id: string, dto: Omit<ChiffreCleVitrineDto, 'id'>): Observable<ChiffreCleVitrineDto> {
    return this.http.put<ChiffreCleVitrineDto>(`${this.base}/chiffres-cles/${id}`, dto);
  }
  deleteChiffreCle(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/chiffres-cles/${id}`);
  }

  // --- Équipe de direction ---
  findAllEquipe(): Observable<MembreEquipeVitrineDto[]> {
    return this.http.get<MembreEquipeVitrineDto[]>(`${this.base}/equipe`);
  }
  createMembreEquipe(dto: Omit<MembreEquipeVitrineDto, 'id' | 'photo'>): Observable<MembreEquipeVitrineDto> {
    return this.http.post<MembreEquipeVitrineDto>(`${this.base}/equipe`, dto);
  }
  updateMembreEquipe(id: string, dto: Omit<MembreEquipeVitrineDto, 'id' | 'photo'>): Observable<MembreEquipeVitrineDto> {
    return this.http.put<MembreEquipeVitrineDto>(`${this.base}/equipe/${id}`, dto);
  }
  deleteMembreEquipe(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/equipe/${id}`);
  }
  uploaderPhotoMembreEquipe(id: string, fichier: File): Observable<MembreEquipeVitrineDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<MembreEquipeVitrineDto>(`${this.base}/equipe/${id}/photo`, formData);
  }

  // --- Témoignages ---
  findAllTemoignages(): Observable<TemoignageVitrineDto[]> {
    return this.http.get<TemoignageVitrineDto[]>(`${this.base}/temoignages`);
  }
  createTemoignage(dto: Omit<TemoignageVitrineDto, 'id' | 'photo'>): Observable<TemoignageVitrineDto> {
    return this.http.post<TemoignageVitrineDto>(`${this.base}/temoignages`, dto);
  }
  updateTemoignage(id: string, dto: Omit<TemoignageVitrineDto, 'id' | 'photo'>): Observable<TemoignageVitrineDto> {
    return this.http.put<TemoignageVitrineDto>(`${this.base}/temoignages/${id}`, dto);
  }
  deleteTemoignage(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/temoignages/${id}`);
  }
  uploaderPhotoTemoignage(id: string, fichier: File): Observable<TemoignageVitrineDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<TemoignageVitrineDto>(`${this.base}/temoignages/${id}/photo`, formData);
  }

  // --- Partenaires ---
  findAllPartenaires(): Observable<PartenaireVitrineDto[]> {
    return this.http.get<PartenaireVitrineDto[]>(`${this.base}/partenaires`);
  }
  createPartenaire(dto: Omit<PartenaireVitrineDto, 'id' | 'logo'>): Observable<PartenaireVitrineDto> {
    return this.http.post<PartenaireVitrineDto>(`${this.base}/partenaires`, dto);
  }
  updatePartenaire(id: string, dto: Omit<PartenaireVitrineDto, 'id' | 'logo'>): Observable<PartenaireVitrineDto> {
    return this.http.put<PartenaireVitrineDto>(`${this.base}/partenaires/${id}`, dto);
  }
  deletePartenaire(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/partenaires/${id}`);
  }
  uploaderLogoPartenaire(id: string, fichier: File): Observable<PartenaireVitrineDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<PartenaireVitrineDto>(`${this.base}/partenaires/${id}/logo`, formData);
  }
}
