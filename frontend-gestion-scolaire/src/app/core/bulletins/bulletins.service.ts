import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { executer } from '../formulaire/confirmation';
import { montrerDocument } from '../formulaire/fichiers';
import {
  AppreciationBulletinDto, AvancementDto, BulletinFamilleDto, CalculNiveauDto, ClasseBulletinsDto, EnvoiBulletinDto, HistoriqueBulletinDto, LigneBulletinDto, PublicationFaiteDto, PublicationSaisieDto, ReglagesBulletinDto,
  RetenuDto,
} from './bulletins.model';

/** Bulletins d'une école, du calcul à la remise aux parents. */
@Injectable({ providedIn: 'root' })
export class BulletinsEcoleService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/bulletins`;
  private readonly famille = `${environment.apiUrl}/espace-eleve/bulletins`;

  avancement(periodeId: string): Observable<AvancementDto[]> {
    return this.http.get<AvancementDto[]>(`${this.base}/avancement`, { params: { periodeId } });
  }

  classe(classeId: string, periodeId: string): Observable<ClasseBulletinsDto> {
    return this.http.get<ClasseBulletinsDto>(`${this.base}/classe`, { params: { classeId, periodeId } });
  }

  deLEleve(eleveId: string): Observable<HistoriqueBulletinDto[]> {
    return this.http.get<HistoriqueBulletinDto[]>(`${this.base}/eleve/${eleveId}`);
  }

  lignes(id: string): Observable<LigneBulletinDto[]> {
    return this.http.get<LigneBulletinDto[]>(`${this.base}/${id}/lignes`);
  }

  calculer(classeId: string, periodeId: string): Observable<{ nombre: number }> {
    return this.http.post<{ nombre: number }>(`${this.base}/calculer`, null, { params: { classeId, periodeId } });
  }

  calculerLeNiveau(niveauId: string, periodeId: string): Observable<CalculNiveauDto[]> {
    return this.http.post<CalculNiveauDto[]>(`${this.base}/calculer-niveau`, null, { params: { niveauId, periodeId } });
  }

  controler(classeId: string, periodeId: string): Observable<{ nombre: number }> {
    return this.http.post<{ nombre: number }>(`${this.base}/controler`, null, { params: { classeId, periodeId } });
  }

  publier(saisie: PublicationSaisieDto): Observable<PublicationFaiteDto> {
    return this.http.post<PublicationFaiteDto>(`${this.base}/publier`, saisie);
  }

  nouvelleVersion(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/nouvelle-version`, null);
  }

  supprimer(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  // --- Appréciations ---

  appreciations(classeId: string, periodeId: string, matiereId: string): Observable<AppreciationBulletinDto[]> {
    return this.http.get<AppreciationBulletinDto[]>(`${this.base}/appreciations`, { params: { classeId, periodeId, matiereId } });
  }

  ecrireAppreciations(appreciations: { ligneId: string; texte: string }[]): Observable<void> {
    return this.http.put<void>(`${this.base}/appreciations`, { appreciations });
  }

  /** mention vide : celle des seuils de l'école ; AUCUNE : pas de mention. */
  ecrireConseil(id: string, appreciation: string, mention: string): Observable<void> {
    return this.http.put<void>(`${this.base}/${id}/conseil`, { appreciation, mention });
  }

  // --- Impression ---

  montrer(id: string, eleve: string, ensuite: () => void = () => undefined): void {
    this.voir(`${this.base}/${id}/pdf`, `bulletin-${eleve}.pdf`, ensuite);
  }

  montrerLaClasse(classeId: string, periodeId: string, classe: string, ensuite: () => void): void {
    this.voir(`${this.base}/pdf?classeId=${classeId}&periodeId=${periodeId}`, `bulletins-${classe}.pdf`, ensuite);
  }

  // --- Remise aux parents : la direction seule ---

  envois(classeId: string, periodeId: string): Observable<EnvoiBulletinDto[]> {
    return this.http.get<EnvoiBulletinDto[]>(`${this.base}/envois`, { params: { classeId, periodeId } });
  }

  relancer(classeId: string, periodeId: string): Observable<{ nombre: number }> {
    return this.http.post<{ nombre: number }>(`${this.base}/envois/relancer`, null, { params: { classeId, periodeId } });
  }

  remisSurPapier(bulletins: string[]): Observable<void> {
    return this.http.post<void>(`${this.base}/envois/papier`, { bulletins });
  }

  /** Feuille que les parents signent en prenant le bulletin. */
  emargement(classeId: string, periodeId: string, classe: string): void {
    this.voir(`${this.base}/envois/emargement?classeId=${classeId}&periodeId=${periodeId}`, `remise-des-bulletins-${classe}.pdf`);
  }

  retenus(): Observable<RetenuDto[]> {
    return this.http.get<RetenuDto[]>(`${this.base}/retenus`);
  }

  liberer(id: string, motif: string): Observable<void> {
    return this.http.post<void>(`${this.base}/${id}/liberer`, { motif });
  }

  // --- Réglages ---

  reglages(): Observable<ReglagesBulletinDto> {
    return this.http.get<ReglagesBulletinDto>(`${this.base}/reglages`);
  }

  regler(r: ReglagesBulletinDto): Observable<ReglagesBulletinDto> {
    return this.http.put<ReglagesBulletinDto>(`${this.base}/reglages`, r);
  }

  // --- Familles ---

  pourLaFamille(eleveId: string): Observable<BulletinFamilleDto[]> {
    return this.http.get<BulletinFamilleDto[]>(`${this.famille}/${eleveId}`);
  }

  montrerALaFamille(eleveId: string, b: BulletinFamilleDto): void {
    this.voir(`${this.famille}/${eleveId}/${b.id}/pdf`, `bulletin-${b.periode}.pdf`);
  }

  confirmer(eleveId: string, id: string): Observable<void> {
    return this.http.post<void>(`${this.famille}/${eleveId}/${id}/confirmer`, null);
  }

  private voir(adresse: string, nom: string, ensuite: () => void = () => undefined): void {
    executer(this.http.get(adresse, { responseType: 'blob' }), (b) => {
      montrerDocument(b, nom);
      ensuite();
    }, ensuite);
  }
}
