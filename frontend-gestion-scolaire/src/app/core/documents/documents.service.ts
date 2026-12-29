import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { executer } from '../formulaire/confirmation';
import { montrerDocument } from '../formulaire/fichiers';
import { Page } from '../models/api/page.model';
import { AncienEleveDto, DocumentEcoleDto, ModeleDocumentDto, ReglageDocumentDto, ReglagesDocumentsDto, TypeDocumentEcole } from './documents.model';

/** Certificats, attestations, relevés, listes et dossiers d'une école. */
@Injectable({ providedIn: 'root' })
export class DocumentsEcoleService {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/documents-scolaires`;
  private readonly famille = `${environment.apiUrl}/espace-eleve/documents`;

  registre(recherche: string, type: TypeDocumentEcole | '', page: number): Observable<Page<DocumentEcoleDto>> {
    return this.http.get<Page<DocumentEcoleDto>>(this.base, { params: { recherche, page, ...(type ? { type } : {}) } });
  }

  delivrer(saisie: { type: TypeDocumentEcole; eleveId?: string; classeId?: string; anneeScolaireId: string }): Observable<DocumentEcoleDto> {
    return this.http.post<DocumentEcoleDto>(this.base, saisie);
  }

  montrer(d: DocumentEcoleDto, ensuite: () => void = () => undefined): void {
    this.voir(`${this.base}/${d.id}/pdf`, d, ensuite);
  }

  annuler(id: string, motif: string): Observable<DocumentEcoleDto> {
    return this.http.post<DocumentEcoleDto>(`${this.base}/${id}/annuler`, { motif });
  }

  deLEleve(eleveId: string): Observable<DocumentEcoleDto[]> {
    return this.http.get<DocumentEcoleDto[]>(`${this.base}/eleve/${eleveId}`);
  }

  dossier(eleveId: string): Observable<Blob> {
    return this.http.get(`${this.base}/eleve/${eleveId}/dossier`, { responseType: 'blob' });
  }

  anciens(recherche: string, motif: string, page: number): Observable<Page<AncienEleveDto>> {
    return this.http.get<Page<AncienEleveDto>>(`${this.base}/anciens`, { params: { recherche, page, ...(motif ? { motif } : {}) } });
  }

  // --- Réglages ---

  reglages(): Observable<ReglagesDocumentsDto> {
    return this.http.get<ReglagesDocumentsDto>(`${this.base}/reglages`);
  }

  regler(saisie: ReglageDocumentDto): Observable<ReglagesDocumentsDto> {
    return this.http.put<ReglagesDocumentsDto>(`${this.base}/reglages`, saisie);
  }

  ecrire(m: ModeleDocumentDto): Observable<ReglagesDocumentsDto> {
    return this.http.put<ReglagesDocumentsDto>(`${this.base}/reglages/modeles/${m.type}`, { titre: m.titre, texte: m.texte });
  }

  revenir(type: TypeDocumentEcole): Observable<ReglagesDocumentsDto> {
    return this.http.delete<ReglagesDocumentsDto>(`${this.base}/reglages/modeles/${type}`);
  }

  apercu(m: ModeleDocumentDto): void {
    executer(this.http.post(`${this.base}/reglages/modeles/${m.type}/apercu`, { titre: m.titre, texte: m.texte }, { responseType: 'blob' }), (b) => montrerDocument(b, 'apercu.pdf'));
  }

  image(quoi: 'signature' | 'cachet'): Observable<Blob> {
    return this.http.get(`${this.base}/reglages/images/${quoi}`, { responseType: 'blob' });
  }

  deposer(quoi: 'signature' | 'cachet', fichier: File): Observable<ReglagesDocumentsDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<ReglagesDocumentsDto>(`${this.base}/reglages/images/${quoi}`, corps);
  }

  retirer(quoi: 'signature' | 'cachet'): Observable<ReglagesDocumentsDto> {
    return this.http.delete<ReglagesDocumentsDto>(`${this.base}/reglages/images/${quoi}`);
  }

  // --- Familles ---

  pourLaFamille(eleveId: string): Observable<DocumentEcoleDto[]> {
    return this.http.get<DocumentEcoleDto[]>(`${this.famille}/${eleveId}`);
  }

  montrerALaFamille(eleveId: string, d: DocumentEcoleDto): void {
    this.voir(`${this.famille}/${eleveId}/${d.id}/pdf`, d);
  }

  private voir(adresse: string, d: DocumentEcoleDto, ensuite: () => void = () => undefined): void {
    executer(this.http.get(adresse, { responseType: 'blob' }), (b) => {
      montrerDocument(b, `${d.numero}.pdf`);
      ensuite();
    });
  }
}
