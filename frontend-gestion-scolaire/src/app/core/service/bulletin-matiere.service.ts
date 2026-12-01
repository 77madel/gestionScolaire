import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { BulletinMatiereDto } from '../models/api/bulletin.model';

@Injectable({ providedIn: 'root' })
export class BulletinMatiereService {
  private readonly base = `${environment.apiUrl}/bulletin-matiere`;

  constructor(private http: HttpClient) {}

  findByBulletin(bulletinId: string): Observable<BulletinMatiereDto[]> {
    return this.http.get<BulletinMatiereDto[]>(`${this.base}/bulletin/${bulletinId}`);
  }

  /** Réservé à l'enseignant affecté à cette classe/matière (ou à l'administration/la pédagogie) - cf. NOT-04. */
  saisirAppreciation(id: string, appreciation: string): Observable<BulletinMatiereDto> {
    return this.http.put<BulletinMatiereDto>(`${this.base}/${id}/appreciation`, { appreciation });
  }
}
