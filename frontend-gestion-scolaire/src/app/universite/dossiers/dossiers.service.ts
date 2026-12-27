import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { MonCompteDto } from '../finances/finances.model';
import { MonResultatDto } from '../jurys/jurys.model';
import { telecharger } from '../telechargement';
import {
  ArchivesDto, ContactsSaisieDto, DocumentDossierDto, DossierDto, DoublonsDto, EtatDossier, FusionDto, FusionSaisieDto, IdentiteSaisieDto, ModificationDto, PageDossiersDto,
  PieceARenouvelerDto, PieceDossierDto, ReglageDossierDto, SanctionDto, SanctionSaisieDto,
} from './dossiers.model';

/** API du dossier de l'étudiant (EF-DOS-01, 02, 07 à 10). */
@Injectable({ providedIn: 'root' })
export class DossiersService {
  private readonly base = `${environment.apiUrl}/universite`;

  constructor(private http: HttpClient) {}

  // --- Dossier ---

  chercher(q: string, etat: EtatDossier | '', page: number): Observable<PageDossiersDto> {
    return this.http.get<PageDossiersDto>(`${this.base}/dossiers`, { params: { page, ...(q && { q }), ...(etat && { etat }) } });
  }

  dossier(id: string): Observable<DossierDto> {
    return this.http.get<DossierDto>(`${this.base}/dossiers/${id}`);
  }

  resultats(id: string): Observable<MonResultatDto[]> {
    return this.http.get<MonResultatDto[]>(`${this.base}/dossiers/${id}/resultats`);
  }

  paiements(id: string): Observable<MonCompteDto[]> {
    return this.http.get<MonCompteDto[]>(`${this.base}/dossiers/${id}/paiements`);
  }

  documents(id: string): Observable<DocumentDossierDto[]> {
    return this.http.get<DocumentDossierDto[]>(`${this.base}/dossiers/${id}/documents`);
  }

  historique(id: string): Observable<ModificationDto[]> {
    return this.http.get<ModificationDto[]>(`${this.base}/dossiers/${id}/historique`);
  }

  corriger(id: string, saisie: IdentiteSaisieDto): Observable<DossierDto> {
    return this.http.put<DossierDto>(`${this.base}/dossiers/${id}/identite`, saisie);
  }

  changerContacts(id: string, saisie: ContactsSaisieDto): Observable<DossierDto> {
    return this.http.put<DossierDto>(`${this.base}/dossiers/${id}/contacts`, saisie);
  }

  ouvrirCompte(id: string, email: string): Observable<DossierDto> {
    return this.http.post<DossierDto>(`${this.base}/dossiers/${id}/compte`, { email });
  }

  reglage(): Observable<ReglageDossierDto> {
    return this.http.get<ReglageDossierDto>(`${this.base}/reglage-dossiers`);
  }

  regler(reglage: ReglageDossierDto): Observable<ReglageDossierDto> {
    return this.http.put<ReglageDossierDto>(`${this.base}/reglage-dossiers`, reglage);
  }

  // --- Pièces ---

  pieces(id: string): Observable<PieceDossierDto[]> {
    return this.http.get<PieceDossierDto[]>(`${this.base}/dossiers/${id}/pieces`);
  }

  deposer(id: string, libelle: string, jusquAu: string | null, fichier: File): Observable<PieceDossierDto[]> {
    const corps = new FormData();
    corps.append('libelle', libelle);
    if (jusquAu) corps.append('jusquAu', jusquAu);
    corps.append('fichier', fichier);
    return this.http.post<PieceDossierDto[]>(`${this.base}/dossiers/${id}/pieces`, corps);
  }

  telechargerPiece(id: string, pieceId: string, nom: string): void {
    telecharger(this.http.get(`${this.base}/dossiers/${id}/pieces/${pieceId}`, { responseType: 'blob' }), nom);
  }

  aRenouveler(): Observable<PieceARenouvelerDto[]> {
    return this.http.get<PieceARenouvelerDto[]>(`${this.base}/pieces-etudiant`);
  }

  changerValidite(pieceId: string, jusquAu: string | null): Observable<PieceDossierDto[]> {
    return this.http.put<PieceDossierDto[]>(`${this.base}/pieces-etudiant/${pieceId}`, { jusquAu });
  }

  retirerPiece(pieceId: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/pieces-etudiant/${pieceId}`);
  }

  // --- Sanctions ---

  sanctions(eleveId: string | null): Observable<SanctionDto[]> {
    return this.http.get<SanctionDto[]>(`${this.base}/sanctions`, { params: eleveId ? { eleveId } : {} });
  }

  sanctionner(saisie: SanctionSaisieDto): Observable<SanctionDto> {
    return this.http.post<SanctionDto>(`${this.base}/sanctions`, saisie);
  }

  joindreDecision(id: string, fichier: File): Observable<SanctionDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<SanctionDto>(`${this.base}/sanctions/${id}/document`, corps);
  }

  telechargerDecision(s: SanctionDto): void {
    telecharger(this.http.get(`${this.base}/sanctions/${s.id}/document`, { responseType: 'blob' }), s.nomFichier!);
  }

  annulerSanction(id: string, motif: string): Observable<SanctionDto> {
    return this.http.post<SanctionDto>(`${this.base}/sanctions/${id}/annuler`, { motif });
  }

  // --- Doublons ---

  doublons(): Observable<DoublonsDto> {
    return this.http.get<DoublonsDto>(`${this.base}/doublons`);
  }

  signaler(saisie: FusionSaisieDto): Observable<FusionDto> {
    return this.http.post<FusionDto>(`${this.base}/doublons`, saisie);
  }

  reunir(id: string): Observable<FusionDto> {
    return this.http.post<FusionDto>(`${this.base}/doublons/${id}/valider`, null);
  }

  refuser(id: string, motif: string): Observable<FusionDto> {
    return this.http.post<FusionDto>(`${this.base}/doublons/${id}/refuser`, { motif });
  }

  separer(id: string, motif: string): Observable<FusionDto> {
    return this.http.post<FusionDto>(`${this.base}/doublons/${id}/separer`, { motif });
  }

  // --- Archivage ---

  archives(): Observable<ArchivesDto> {
    return this.http.get<ArchivesDto>(`${this.base}/archives`);
  }

  archiver(eleveIds: string[]): Observable<ArchivesDto> {
    return this.http.post<ArchivesDto>(`${this.base}/archives`, { eleveIds });
  }

  rouvrir(eleveId: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/archives/${eleveId}`);
  }
}
