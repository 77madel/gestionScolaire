import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { CandidatsDto, DocumentDto, FondDto, ModeleDto, MonDocumentDto, ParametresDto, ReconnaissanceDto, ReglageDiplomeDto, RegistreDto, TypeDocument } from './diplomes.model';

/** API des attestations, des diplômes et de leur registre. */
@Injectable({ providedIn: 'root' })
export class DiplomesService {
  private readonly api = `${environment.apiUrl}/universite`;
  private readonly base = `${this.api}/diplomes`;

  constructor(private http: HttpClient) {}

  parametres(): Observable<ParametresDto> {
    return this.http.get<ParametresDto>(`${this.base}/parametres`);
  }

  regler(reglage: ReglageDiplomeDto): Observable<ParametresDto> {
    return this.http.put<ParametresDto>(`${this.base}/reglage`, reglage);
  }

  validerModele(modele: ModeleDto): Observable<ParametresDto> {
    return this.http.put<ParametresDto>(`${this.base}/modeles`, modele);
  }

  apercu(modele: ModeleDto): Observable<Blob> {
    return this.http.post(`${this.base}/modeles/apercu`, modele, { responseType: 'blob' });
  }

  deposerFond(fichier: File): Observable<FondDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<FondDto>(`${this.base}/modeles/fonds`, corps);
  }

  imageFond(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/modeles/fonds/${id}/image`, { responseType: 'blob' });
  }

  deposerSignature(fichier: Blob, nom: string, titulaire: string): Observable<{ id: string }> {
    const corps = new FormData();
    corps.append('fichier', fichier, nom);
    corps.append('titulaire', titulaire);
    return this.http.post<{ id: string }>(`${this.base}/modeles/signatures`, corps);
  }

  imageSignature(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/modeles/signatures/${id}/image`, { responseType: 'blob' });
  }

  candidats(annee: string, formation: string): Observable<CandidatsDto> {
    return this.http.get<CandidatsDto>(`${this.base}/candidats`, { params: { annee, formation } });
  }

  noterQuitus(inscriptionIds: string[], service: string, donne: boolean): Observable<void> {
    return this.http.put<void>(`${this.base}/quitus`, { inscriptionIds, service, donne });
  }

  reconnaitre(dto: ReconnaissanceDto): Observable<void> {
    return this.http.post<void>(`${this.base}/semestres-reconnus`, dto);
  }

  retirerReconnaissance(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/semestres-reconnus/${id}`);
  }

  decrireCompetences(formationId: string, competences: string): Observable<void> {
    return this.http.put<void>(`${this.base}/formations/${formationId}/competences`, { competences });
  }

  /** Crée les documents qui manquent, et rend tous ceux demandés en un seul PDF. */
  editer(type: TypeDocument, inscriptionIds: string[]): Observable<Blob> {
    return this.http.post(`${this.base}/documents`, { type, inscriptionIds }, { responseType: 'blob' });
  }

  imprimer(documentIds: string[]): Observable<Blob> {
    return this.http.post(`${this.base}/documents/imprimer`, { documentIds }, { responseType: 'blob' });
  }

  registre(type: TypeDocument, annee: number): Observable<RegistreDto> {
    return this.http.get<RegistreDto>(`${this.base}/registre`, { params: { type, annee } });
  }

  classeur(type: TypeDocument, annee: number): Observable<Blob> {
    return this.http.get(`${this.base}/registre/excel`, { params: { type, annee }, responseType: 'blob' });
  }

  remettre(id: string, le: string, a: string): Observable<DocumentDto> {
    return this.http.post<DocumentDto>(`${this.base}/documents/${id}/remettre`, { le, a });
  }

  dupliquer(id: string, motif: string): Observable<DocumentDto> {
    return this.http.post<DocumentDto>(`${this.base}/documents/${id}/dupliquer`, { motif });
  }

  annuler(id: string, motif: string): Observable<DocumentDto> {
    return this.http.post<DocumentDto>(`${this.base}/documents/${id}/annuler`, { motif });
  }

  miens(): Observable<MonDocumentDto[]> {
    return this.http.get<MonDocumentDto[]>(`${this.api}/mes-documents`);
  }
}
