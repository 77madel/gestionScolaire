import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AbsenceDto, AlerteAssiduiteDto, AppelPayload, LigneRecapitulatifAssiduiteDto } from '../models/api/absence.model';
import { Page } from '../models/api/page.model';
import { TypeAbsence, TypeMotifAbsence } from '../models/api/enums';

@Injectable({ providedIn: 'root' })
export class AbsenceService {
  private readonly base = `${environment.apiUrl}/absences`;

  constructor(private http: HttpClient) {}

  findById(id: string): Observable<AbsenceDto> {
    return this.http.get<AbsenceDto>(`${this.base}/${id}`);
  }

  findByEleve(eleveId: string, debut: string, fin: string, options?: { page?: number; size?: number }): Observable<Page<AbsenceDto>> {
    const params = new HttpParams()
      .set('debut', debut)
      .set('fin', fin)
      .set('page', options?.page ?? 0)
      .set('size', options?.size ?? 50);
    return this.http.get<Page<AbsenceDto>>(`${this.base}/eleve/${eleveId}`, { params });
  }

  tauxAssiduite(eleveId: string, nombreTotalCreneauxPeriode: number): Observable<number> {
    const params = new HttpParams().set('nombreTotalCreneauxPeriode', nombreTotalCreneauxPeriode);
    return this.http.get<number>(`${this.base}/eleve/${eleveId}/taux-assiduite`, { params });
  }

  /** Compare les absences/retards non justifiés d'un élève sur une période aux seuils d'alerte paramétrés - cf. ABS-05. */
  evaluerAlerte(eleveId: string, debut: string, fin: string): Observable<AlerteAssiduiteDto> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get<AlerteAssiduiteDto>(`${this.base}/eleve/${eleveId}/alerte`, { params });
  }

  enregistrer(payload: { eleveId: string; date: string; type: TypeAbsence; typeMotif?: TypeMotifAbsence; motif?: string; saisiParId: string }): Observable<AbsenceDto> {
    return this.http.post<AbsenceDto>(this.base, payload);
  }

  /** Corrige une absence/retard élève déjà saisie (date, type, motif) - cf. ABS-03/ABS-04. */
  modifier(id: string, payload: { date: string; type: TypeAbsence; typeMotif?: TypeMotifAbsence; motif?: string }): Observable<AbsenceDto> {
    return this.http.put<AbsenceDto>(`${this.base}/${id}`, payload);
  }

  /** Justifie une absence/retard élève avec un motif catégorisé (maladie, autorisation, sans motif) - cf. ABS-04. */
  justifier(id: string, typeMotif: TypeMotifAbsence, motif?: string): Observable<AbsenceDto> {
    let params = new HttpParams().set('typeMotif', typeMotif);
    if (motif) params = params.set('motif', motif);
    return this.http.post<AbsenceDto>(`${this.base}/${id}/justifier`, {}, { params });
  }

  /** Ajoute/remplace la pièce jointe justificative (certificat médical, autorisation...) d'une absence - cf. ABS-04. */
  ajouterJustificatif(id: string, fichier: File): Observable<AbsenceDto> {
    const formData = new FormData();
    formData.append('fichier', fichier);
    return this.http.post<AbsenceDto>(`${this.base}/${id}/justificatif`, formData);
  }

  /** L'endpoint est protégé par JWT : on récupère le blob via HttpClient (pas de lien direct). */
  previsualiserJustificatif(id: string): Observable<Blob> {
    return this.http.get(`${this.base}/${id}/justificatif`, { responseType: 'blob' });
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  /** Modifications ponctuelles (absence enseignant / remplacement / déplacement) d'une classe sur une période - cf. EDT-06. */
  findModificationsPonctuellesClasse(classeId: string, debut: string, fin: string): Observable<AbsenceDto[]> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get<AbsenceDto[]>(`${this.base}/classe/${classeId}/modifications-ponctuelles`, { params });
  }

  /** Tuteurs notifiables (compte lié) des élèves de la classe - cf. EDT-06. */
  findDestinatairesClasse(classeId: string): Observable<{ utilisateurId: string; nom: string; prenom: string }[]> {
    return this.http.get<{ utilisateurId: string; nom: string; prenom: string }[]>(`${this.base}/classe/${classeId}/destinataires`);
  }

  declarerAbsenceEnseignant(payload: {
    enseignantId: string;
    creneauId: string;
    date: string;
    motif?: string;
    saisiParId: string;
  }): Observable<AbsenceDto> {
    return this.http.post<AbsenceDto>(`${this.base}/enseignant`, { ...payload, type: 'ABSENCE_ENSEIGNANT' });
  }

  affecterRemplacant(absenceId: string, enseignantRemplacantId: string): Observable<AbsenceDto> {
    const params = new HttpParams().set('enseignantRemplacantId', enseignantRemplacantId);
    return this.http.post<AbsenceDto>(`${this.base}/${absenceId}/remplacant`, {}, { params });
  }

  deplacerCours(payload: {
    creneauId: string;
    date: string;
    nouvelleDate: string;
    nouvelHeureDebut: string;
    nouvelHeureFin: string;
    nouvelleSalleId: string;
    motif?: string;
    saisiParId: string;
  }): Observable<AbsenceDto> {
    return this.http.post<AbsenceDto>(`${this.base}/deplacement`, { ...payload, type: 'DEPLACEMENT' });
  }

  /** Appel déjà enregistré (absents/retards) pour un créneau et une date - cf. ABS-01. */
  findAppelExistant(creneauId: string, date: string): Observable<AbsenceDto[]> {
    const params = new HttpParams().set('creneauId', creneauId).set('date', date);
    return this.http.get<AbsenceDto[]>(`${this.base}/appel`, { params });
  }

  /** Enregistre l'appel (absents/retards) d'une classe pour un créneau/date - cf. ABS-01. */
  enregistrerAppel(payload: AppelPayload): Observable<AbsenceDto[]> {
    return this.http.post<AbsenceDto[]>(`${this.base}/appel`, payload);
  }

  /** État récapitulatif d'assiduité d'un élève sur une période (mensuelle, trimestrielle, annuelle...) - cf. ABS-07. */
  recapitulatifEleve(eleveId: string, debut: string, fin: string): Observable<LigneRecapitulatifAssiduiteDto> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get<LigneRecapitulatifAssiduiteDto>(`${this.base}/eleve/${eleveId}/recapitulatif`, { params });
  }

  /** État récapitulatif d'assiduité de chaque élève d'une classe sur une période - cf. ABS-07. */
  recapitulatifClasse(classeId: string, debut: string, fin: string): Observable<LigneRecapitulatifAssiduiteDto[]> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get<LigneRecapitulatifAssiduiteDto[]>(`${this.base}/classe/${classeId}/recapitulatif`, { params });
  }

  /** PDF de l'état récapitulatif d'assiduité d'un élève sur une période - cf. ABS-07. */
  recapitulatifElevePdf(eleveId: string, debut: string, fin: string): Observable<Blob> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get(`${this.base}/eleve/${eleveId}/recapitulatif/pdf`, { params, responseType: 'blob' });
  }

  /** PDF de l'état récapitulatif d'assiduité d'une classe sur une période - cf. ABS-07. */
  recapitulatifClassePdf(classeId: string, debut: string, fin: string): Observable<Blob> {
    const params = new HttpParams().set('debut', debut).set('fin', fin);
    return this.http.get(`${this.base}/classe/${classeId}/recapitulatif/pdf`, { params, responseType: 'blob' });
  }
}
