import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { NotificationDto } from '../models/api/notification.model';
import { CanalNotification, TypeNotification } from '../models/api/enums';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly base = `${environment.apiUrl}/notifications`;

  constructor(private http: HttpClient) {}

  envoyer(destinataireId: string, type: TypeNotification, canal: CanalNotification, contenu: string): Observable<NotificationDto> {
    const params = new HttpParams().set('destinataireId', destinataireId);
    return this.http.post<NotificationDto>(this.base, { type, canal, contenu }, { params });
  }
}
