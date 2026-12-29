import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { environment } from '../../../environments/environment';
import { StatutDossier, StatutScolarite } from '../models/api/enums';
import Swal from 'sweetalert2';

export interface ExportElevesFiltres {
  classeId?: string;
  niveauId?: string;
  statut?: StatutScolarite;
  sexe?: 'M' | 'F';
  dossier?: StatutDossier;
}

@Injectable({ providedIn: 'root' })
export class ExportService {
  private readonly base = `${environment.apiUrl}/export/eleves`;
  private readonly baseExport = `${environment.apiUrl}/export`;

  constructor(private http: HttpClient) {}

  private params(filtres: ExportElevesFiltres): HttpParams {
    let params = new HttpParams();
    if (filtres.classeId) params = params.set('classeId', filtres.classeId);
    if (filtres.niveauId) params = params.set('niveauId', filtres.niveauId);
    if (filtres.statut) params = params.set('statut', filtres.statut);
    if (filtres.sexe) params = params.set('sexe', filtres.sexe);
    if (filtres.dossier) params = params.set('dossier', filtres.dossier);
    return params;
  }

  /** Télécharge directement le PDF de la liste des élèves inscrits (filtrable classe/niveau/statut). */
  exporterPdf(filtres: ExportElevesFiltres): void {
    this.http.get(`${this.base}/pdf`, { params: this.params(filtres), responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, 'liste-eleves.pdf'),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export PDF a échoué." }),
    });
  }

  /** Télécharge directement l'export Excel (.xlsx) de la liste des élèves inscrits. */
  exporterExcel(filtres: ExportElevesFiltres): void {
    this.http.get(`${this.base}/excel`, { params: this.params(filtres), responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, 'liste-eleves.xlsx'),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export Excel a échoué." }),
    });
  }

  /** Télécharge directement la fiche de charge horaire (PDF) d'un enseignant - cf. CLS-08. */
  exporterFicheChargeEnseignant(enseignantId: string, nomFichier: string): void {
    this.http.get(`${this.baseExport}/enseignants/${enseignantId}/fiche-charge/pdf`, { responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, nomFichier),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export de la fiche de charge a échoué." }),
    });
  }

  /** Télécharge l'emploi du temps d'une classe en PDF, pour affichage/impression - cf. EDT-07. */
  exporterEdtClasse(classeId: string, anneeScolaireId: string, nomFichier: string): void {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    this.http.get(`${this.baseExport}/edt/classe/${classeId}/pdf`, { params, responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, nomFichier),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export de l'emploi du temps a échoué." }),
    });
  }

  /** Télécharge l'emploi du temps d'un enseignant en PDF - cf. EDT-07. */
  exporterEdtEnseignant(enseignantId: string, anneeScolaireId: string, nomFichier: string): void {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    this.http.get(`${this.baseExport}/edt/enseignant/${enseignantId}/pdf`, { params, responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, nomFichier),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export de l'emploi du temps a échoué." }),
    });
  }

  /** Télécharge l'emploi du temps d'une salle en PDF - cf. EDT-07. */
  exporterEdtSalle(salleId: string, anneeScolaireId: string, nomFichier: string): void {
    const params = new HttpParams().set('anneeScolaireId', anneeScolaireId);
    this.http.get(`${this.baseExport}/edt/salle/${salleId}/pdf`, { params, responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, nomFichier),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export de l'emploi du temps a échoué." }),
    });
  }

  private declencherTelechargement(blob: Blob, nomFichier: string): void {
    const url = window.URL.createObjectURL(blob);
    const lien = document.createElement('a');
    lien.href = url;
    lien.download = nomFichier;
    lien.click();
    window.URL.revokeObjectURL(url);
  }
}
