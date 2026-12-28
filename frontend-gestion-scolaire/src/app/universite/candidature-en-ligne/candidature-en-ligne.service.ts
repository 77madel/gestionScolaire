import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AccesCandidatDto, CandidatureSaisieDto, PieceDeposeeDto, StatutCandidature } from '../scolarite.model';

export interface CampagnePubliqueDto {
  id: string;
  formation: string;
  niveau: number;
  annee: string;
  fin: string;
  pieces: string[];
}

export interface AccueilCandidatureDto {
  universite: string;
  campagnes: CampagnePubliqueDto[];
}

export interface OuvertureDto {
  campagneId: string;
  nom: string;
  prenom: string;
  telephone: string;
  email: string | null;
}

export interface DossierEnLigneDto {
  numero: string;
  statut: StatutCandidature;
  formation: string;
  niveau: number;
  fin: string;
  ouverte: boolean;
  dossier: CandidatureSaisieDto;
  pieces: PieceDeposeeDto[];
  manques: string[];
  motifDecision: string | null;
}

/** API publique des candidatures : aucun compte, chaque dossier s'ouvre avec son numéro et son code. */
@Injectable({ providedIn: 'root' })
export class CandidatureEnLigneService {
  constructor(private http: HttpClient) {}

  accueil(universite: string): Observable<AccueilCandidatureDto> {
    return this.http.get<AccueilCandidatureDto>(this.url(universite));
  }

  ouvrir(universite: string, ouverture: OuvertureDto): Observable<AccesCandidatDto> {
    return this.http.post<AccesCandidatDto>(this.url(universite), ouverture);
  }

  dossier(universite: string, acces: AccesCandidatDto): Observable<DossierEnLigneDto> {
    return this.http.get<DossierEnLigneDto>(`${this.url(universite)}/dossier`, this.options(acces));
  }

  enregistrer(universite: string, acces: AccesCandidatDto, dossier: CandidatureSaisieDto): Observable<DossierEnLigneDto> {
    return this.http.put<DossierEnLigneDto>(`${this.url(universite)}/dossier`, dossier, this.options(acces));
  }

  deposer(universite: string, acces: AccesCandidatDto, pieceId: string, fichier: File): Observable<DossierEnLigneDto> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    return this.http.post<DossierEnLigneDto>(`${this.url(universite)}/dossier/pieces/${pieceId}`, corps, this.options(acces));
  }

  envoyer(universite: string, acces: AccesCandidatDto): Observable<DossierEnLigneDto> {
    return this.http.post<DossierEnLigneDto>(`${this.url(universite)}/dossier/envoyer`, null, this.options(acces));
  }

  private url(universite: string): string {
    return `${environment.apiUrl}/public/candidatures/${encodeURIComponent(universite)}`;
  }

  /** En en-têtes et non dans l'adresse, qui resterait dans l'historique du navigateur. */
  private options(acces: AccesCandidatDto) {
    return { headers: { 'X-Candidature-Numero': acces.numero.trim(), 'X-Candidature-Code': acces.code.trim() } };
  }
}
