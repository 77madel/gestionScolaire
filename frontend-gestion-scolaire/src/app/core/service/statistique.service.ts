import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { TableauBordDto } from '../models/api/tableau-bord.model';
import { FicheUniversiteDto, StatistiquesPlateformeDto } from '../models/api/statistiques-plateforme.model';
import Swal from 'sweetalert2';

/** Tableau de bord de direction - cf. StatistiqueController côté backend (STA-01/STA-03). */
@Injectable({ providedIn: 'root' })
export class StatistiqueService {
  private readonly base = `${environment.apiUrl}/statistiques`;

  constructor(private http: HttpClient) {}

  tableauBord(): Observable<TableauBordDto> {
    return this.http.get<TableauBordDto>(`${this.base}/tableau-bord`);
  }

  /** Agrégats tous établissements confondus - vue plateforme réservée au SUPER_ADMIN. */
  plateforme(): Observable<StatistiquesPlateformeDto> {
    return this.http.get<StatistiquesPlateformeDto>(`${this.base}/plateforme`);
  }

  /** Une fiche de chiffres par université, réservée au SUPER_ADMIN. */
  universites(): Observable<FicheUniversiteDto[]> {
    return this.http.get<FicheUniversiteDto[]>(`${this.base}/plateforme/universites`);
  }

  /** Télécharge directement le tableau de bord en PDF (reporting interne/autorités éducatives) - cf. STA-03. */
  exporterPdf(): void {
    this.http.get(`${this.base}/tableau-bord/pdf`, { responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, 'tableau-bord.pdf'),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export PDF a échoué." }),
    });
  }

  /** Télécharge directement le tableau de bord en Excel (.xlsx) - cf. STA-03. */
  exporterExcel(): void {
    this.http.get(`${this.base}/tableau-bord/excel`, { responseType: 'blob' }).subscribe({
      next: (blob) => this.declencherTelechargement(blob, 'tableau-bord.xlsx'),
      error: (err) => Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'export Excel a échoué." }),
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
