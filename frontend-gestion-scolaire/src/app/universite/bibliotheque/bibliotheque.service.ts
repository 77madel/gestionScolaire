import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Diffusion } from '../stages/stages.model';
import { telecharger } from '../telechargement';
import {
  CatalogueDto, EtatExemplaire, GenreOuvrage, LecteurCourtDto, LecteurDto, MemoireACataloguerDto, OuvrageDetailDto, OuvrageDto, OuvrageSaisie, ReglageBibliothequeDto, RetourDto,
  SuiviBibliothequeDto,
} from './bibliotheque.model';

/** API de la bibliothèque. */
@Injectable({ providedIn: 'root' })
export class BibliothequeService {
  private readonly base = `${environment.apiUrl}/universite/bibliotheque`;

  constructor(private http: HttpClient) {}

  // --- Catalogue ---

  chercher(texte: string, genre: GenreOuvrage | '', archives: boolean, page: number): Observable<CatalogueDto> {
    return this.http.get<CatalogueDto>(`${this.base}/catalogue`, { params: { texte, archives, page, ...(genre ? { genre } : {}) } });
  }

  fichier(o: OuvrageDto): void {
    telecharger(this.http.get(`${this.base}/catalogue/${o.id}/fichier`, { responseType: 'blob' }), o.nomFichier ?? `${o.soutenu ? 'memoire' : 'document'}.pdf`);
  }

  ouvrage(id: string): Observable<OuvrageDetailDto> {
    return this.http.get<OuvrageDetailDto>(`${this.base}/ouvrages/${id}`);
  }

  enregistrer(id: string | null, saisie: OuvrageSaisie): Observable<OuvrageDetailDto> {
    return id ? this.http.put<OuvrageDetailDto>(`${this.base}/ouvrages/${id}`, saisie) : this.http.post<OuvrageDetailDto>(`${this.base}/ouvrages`, saisie);
  }

  archiver(id: string, archive: boolean): Observable<OuvrageDetailDto> {
    return this.http.post<OuvrageDetailDto>(`${this.base}/ouvrages/${id}/archivage`, {}, { params: { archive } });
  }

  joindre(id: string, fichier: File): Observable<OuvrageDetailDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<OuvrageDetailDto>(`${this.base}/ouvrages/${id}/fichier`, corps);
  }

  changerAccord(id: string, diffusion: Diffusion, motif: string): Observable<OuvrageDetailDto> {
    return this.http.post<OuvrageDetailDto>(`${this.base}/ouvrages/${id}/accord`, { diffusion, motif });
  }

  ajouter(id: string, nombre: number, code: string | null): Observable<OuvrageDetailDto> {
    return this.http.post<OuvrageDetailDto>(`${this.base}/ouvrages/${id}/exemplaires`, { nombre, code });
  }

  changerEtat(exemplaireId: string, etat: EtatExemplaire): Observable<OuvrageDetailDto> {
    return this.http.post<OuvrageDetailDto>(`${this.base}/exemplaires/${exemplaireId}/etat`, {}, { params: { etat } });
  }

  memoires(): Observable<MemoireACataloguerDto[]> {
    return this.http.get<MemoireACataloguerDto[]>(`${this.base}/memoires`);
  }

  cataloguer(id: string, cote: string, sujets: string | null): Observable<OuvrageDetailDto> {
    return this.http.post<OuvrageDetailDto>(`${this.base}/memoires/${id}`, { cote, sujets });
  }

  // --- Guichet ---

  suivi(): Observable<SuiviBibliothequeDto> {
    return this.http.get<SuiviBibliothequeDto>(`${this.base}/prets`);
  }

  lecteurs(texte: string): Observable<LecteurCourtDto[]> {
    return this.http.get<LecteurCourtDto[]>(`${this.base}/lecteurs`, { params: { texte } });
  }

  lecteur(l: LecteurCourtDto): Observable<LecteurDto> {
    return this.http.get<LecteurDto>(`${this.base}/lecteurs/${l.profil}/${l.id}`);
  }

  preter(code: string, l: LecteurCourtDto): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/prets`, { code, profil: l.profil, lecteurId: l.id });
  }

  rendre(code: string): Observable<RetourDto> {
    return this.http.post<RetourDto>(`${this.base}/retours`, { code });
  }

  prolonger(pretId: string, lemien: boolean): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/${lemien ? 'moi/' : ''}prets/${pretId}/prolonger`, {});
  }

  noterPerdu(pretId: string): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/prets/${pretId}/perdu`, {});
  }

  regler(pretId: string, observation: string): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/prets/${pretId}/reglement`, { observation });
  }

  reserverPour(ouvrageId: string, matricule: string): Observable<OuvrageDetailDto> {
    return this.http.post<OuvrageDetailDto>(`${this.base}/ouvrages/${ouvrageId}/reservations`, { matricule });
  }

  annulerReservation(id: string): Observable<void> {
    return this.http.post<void>(`${this.base}/reservations/${id}/annuler`, {});
  }

  noterQuitus(eleveId: string, donne: boolean): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/lecteurs/ETUDIANT/${eleveId}/quitus`, {}, { params: { donne } });
  }

  attestation(l: LecteurCourtDto): void {
    telecharger(this.http.get(`${this.base}/lecteurs/${l.profil}/${l.id}/quitus`, { responseType: 'blob' }), `quitus-bibliotheque-${l.matricule}.pdf`);
  }

  // --- Lecteur connecté ---

  moi(): Observable<LecteurDto> {
    return this.http.get<LecteurDto>(`${this.base}/moi`);
  }

  reserver(ouvrageId: string): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/moi/reservations`, { ouvrageId });
  }

  annulerLaMienne(id: string): Observable<LecteurDto> {
    return this.http.post<LecteurDto>(`${this.base}/moi/reservations/${id}/annuler`, {});
  }

  // --- Réglages ---

  reglage(): Observable<ReglageBibliothequeDto> {
    return this.http.get<ReglageBibliothequeDto>(`${this.base}/reglage`);
  }

  reglerRegles(reglage: ReglageBibliothequeDto): Observable<ReglageBibliothequeDto> {
    return this.http.put<ReglageBibliothequeDto>(`${this.base}/reglage`, reglage);
  }
}
