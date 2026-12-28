import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { telecharger } from '../telechargement';
import {
  ApercuEtatDto,
  ContratDto,
  ContratSaisieDto,
  DossierDto,
  EnseignantServiceDto,
  EtapeHeure,
  EtatDetailDto,
  EtatVacationDto,
  FicheEnseignantDto,
  HeuresDto,
  PaiementEtatDto,
  PieceEnseignantDto,
  ReglageVacationDto,
  TauxDto,
  TypePiece,
} from './vacations.model';

/** API des dossiers d'enseignants, des contrats, des heures et des états de vacation. */
@Injectable({ providedIn: 'root' })
export class VacationsService {
  private readonly base = `${environment.apiUrl}/universite/vacations`;
  private readonly miennes = `${environment.apiUrl}/universite/mes-heures`;

  constructor(private http: HttpClient) {}

  // --- Enseignants ---

  enseignants(annee: string): Observable<EnseignantServiceDto[]> {
    return this.http.get<EnseignantServiceDto[]>(`${this.base}/enseignants`, { params: { annee } });
  }

  fiche(id: string, annee: string): Observable<FicheEnseignantDto> {
    return this.http.get<FicheEnseignantDto>(`${this.base}/enseignants/${id}`, { params: { annee } });
  }

  enregistrerDossier(id: string, dossier: DossierDto): Observable<void> {
    return this.http.put<void>(`${this.base}/enseignants/${id}/dossier`, dossier);
  }

  deposer(id: string, type: TypePiece, fichier: File): Observable<void> {
    return this.http.post<void>(`${this.base}/enseignants/${id}/pieces`, corps(fichier), { params: { type } });
  }

  retirerPiece(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/pieces/${id}`);
  }

  telechargerPiece(p: PieceEnseignantDto): void {
    this.telecharger(`${this.base}/pieces/${p.id}`, p.nom);
  }

  telechargerService(e: EnseignantServiceDto, annee: string, mien: boolean): void {
    this.telecharger(`${mien ? this.miennes : `${this.base}/enseignants/${e.id}`}/service`, `fiche-service-${e.matricule}.pdf`, { annee });
  }

  telechargerHeures(e: EnseignantServiceDto, annee: string, mien: boolean): void {
    this.telecharger(mien ? `${this.miennes}/document` : `${this.base}/enseignants/${e.id}/heures`, `etat-heures-${e.matricule}.pdf`, { annee });
  }

  // --- Contrats ---

  creerContrat(enseignantId: string, contrat: ContratSaisieDto): Observable<void> {
    return this.http.post<void>(`${this.base}/enseignants/${enseignantId}/contrats`, contrat);
  }

  deposerContrat(id: string, fichier: File): Observable<void> {
    return this.http.post<void>(`${this.base}/contrats/${id}/signe`, corps(fichier));
  }

  arreterContrat(id: string, dernierJour: string, motif: string): Observable<void> {
    return this.http.post<void>(`${this.base}/contrats/${id}/arreter`, { dernierJour, motif });
  }

  supprimerContrat(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/contrats/${id}`);
  }

  telechargerContrat(c: ContratDto, mien: boolean): void {
    this.telecharger(mien ? `${this.miennes}/contrats/${c.id}` : `${this.base}/contrats/${c.id}/document`, `contrat-${c.numero}.pdf`);
  }

  telechargerContratSigne(c: ContratDto): void {
    this.telecharger(`${this.base}/contrats/${c.id}/signe`, c.fichier!);
  }

  // --- Heures ---

  heures(annee: string, etape: EtapeHeure, enseignant: string): Observable<HeuresDto> {
    return this.http.get<HeuresDto>(`${this.base}/heures`, { params: { annee, etape, ...(enseignant ? { enseignant } : {}) } });
  }

  valider(annee: string, seances: string[]): Observable<void> {
    return this.http.post<void>(`${this.base}/heures/valider`, { seances }, { params: { annee } });
  }

  approuver(annee: string, seances: string[]): Observable<void> {
    return this.http.post<void>(`${this.base}/heures/approuver`, { seances }, { params: { annee } });
  }

  renvoyer(annee: string, seances: string[], motif: string): Observable<void> {
    return this.http.post<void>(`${this.base}/heures/renvoyer`, { seances, motif }, { params: { annee } });
  }

  // --- États de vacation ---

  etats(annee: string): Observable<EtatVacationDto[]> {
    return this.http.get<EtatVacationDto[]>(`${this.base}/etats`, { params: { annee } });
  }

  aPayer(annee: string, jusquAu: string): Observable<ApercuEtatDto[]> {
    return this.http.get<ApercuEtatDto[]>(`${this.base}/etats/a-payer`, { params: { annee, jusquAu } });
  }

  etablir(annee: string, enseignant: string, jusquAu: string): Observable<EtatDetailDto> {
    return this.http.post<EtatDetailDto>(`${this.base}/etats`, { annee, enseignant, jusquAu });
  }

  etat(id: string): Observable<EtatDetailDto> {
    return this.http.get<EtatDetailDto>(`${this.base}/etats/${id}`);
  }

  payer(id: string, paiement: PaiementEtatDto): Observable<EtatDetailDto> {
    return this.http.post<EtatDetailDto>(`${this.base}/etats/${id}/payer`, paiement);
  }

  annuler(id: string, motif: string): Observable<EtatDetailDto> {
    return this.http.post<EtatDetailDto>(`${this.base}/etats/${id}/annuler`, { motif });
  }

  telechargerEtat(e: EtatVacationDto, mien: boolean): void {
    this.telecharger(mien ? `${this.miennes}/etats/${e.id}` : `${this.base}/etats/${e.id}/document`, `etat-vacation-${e.numero}.pdf`);
  }

  telechargerClasseur(annee: string, libelle: string): void {
    this.telecharger(`${this.base}/etats/classeur`, `etats-vacation-${libelle}.xlsx`, { annee });
  }

  // --- Réglage ---

  reglage(): Observable<ReglageVacationDto> {
    return this.http.get<ReglageVacationDto>(`${this.base}/reglage`);
  }

  regler(reglage: ReglageVacationDto): Observable<ReglageVacationDto> {
    return this.http.put<ReglageVacationDto>(`${this.base}/reglage`, reglage);
  }

  taux(): Observable<TauxDto[]> {
    return this.http.get<TauxDto[]>(`${this.base}/taux`);
  }

  ajouterTaux(taux: TauxDto): Observable<TauxDto[]> {
    return this.http.post<TauxDto[]>(`${this.base}/taux`, taux);
  }

  retirerTaux(id: string): Observable<TauxDto[]> {
    return this.http.delete<TauxDto[]>(`${this.base}/taux/${id}`);
  }

  // --- Enseignant connecté ---

  maFiche(annee: string): Observable<FicheEnseignantDto> {
    return this.http.get<FicheEnseignantDto>(this.miennes, { params: { annee } });
  }

  mesSeances(annee: string, etape: EtapeHeure | ''): Observable<HeuresDto> {
    return this.http.get<HeuresDto>(`${this.miennes}/seances`, { params: { annee, ...(etape ? { etape } : {}) } });
  }

  private telecharger(url: string, nom: string, params: Record<string, string> = {}): void {
    telecharger(this.http.get(url, { responseType: 'blob', params }), nom);
  }
}

function corps(fichier: File): FormData {
  const formulaire = new FormData();
  formulaire.append('fichier', fichier);
  return formulaire;
}
