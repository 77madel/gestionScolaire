import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { LienGarant, StatutInscription } from '../scolarite.model';

export interface AccesEtudiant {
  matricule: string;
  code: string;
}

export interface CoordonneesDto {
  telephone: string | null;
  email: string | null;
  adresse: string | null;
  garantNom: string | null;
  garantLien: LienGarant | null;
  garantTelephone: string | null;
}

export interface DossierReinscriptionDto {
  universite: string;
  matricule: string;
  nom: string;
  prenom: string;
  annee: string;
  formation: string;
  niveau: number;
  passage: boolean;
  limite: string;
  /** L'étudiant peut encore confirmer. */
  ouverte: boolean;
  coordonnees: CoordonneesDto;
  /** Null tant qu'il n'a pas confirmé. */
  statut: StatutInscription | null;
  montant: number;
  minimum: number;
  verse: number;
}

/** API publique des réinscriptions : aucun compte, le matricule et le code voyagent en en-têtes. */
@Injectable({ providedIn: 'root' })
export class ReinscriptionEnLigneService {
  constructor(private http: HttpClient) {}

  dossier(universite: string, acces: AccesEtudiant): Observable<DossierReinscriptionDto> {
    return this.http.get<DossierReinscriptionDto>(this.url(universite), { headers: this.entetes(acces) });
  }

  confirmer(universite: string, acces: AccesEtudiant, coordonnees: CoordonneesDto): Observable<DossierReinscriptionDto> {
    return this.http.post<DossierReinscriptionDto>(`${this.url(universite)}/confirmer`, coordonnees, { headers: this.entetes(acces) });
  }

  certificat(universite: string, acces: AccesEtudiant): Observable<Blob> {
    return this.http.get(`${this.url(universite)}/certificat`, { headers: this.entetes(acces), responseType: 'blob' });
  }

  private url(universite: string): string {
    return `${environment.apiUrl}/public/reinscriptions/${encodeURIComponent(universite)}`;
  }

  private entetes(acces: AccesEtudiant): Record<string, string> {
    return { 'X-Etudiant-Matricule': acces.matricule.trim(), 'X-Etudiant-Code': acces.code.trim() };
  }
}
