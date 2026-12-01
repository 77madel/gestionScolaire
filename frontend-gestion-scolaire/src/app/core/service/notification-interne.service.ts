import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { NotificationInterneDto, TypeNotificationInterne } from '../models/api/notification-interne.model';
import { Page } from '../models/api/page.model';

/** Fil d'actualité (page "Mes notifications") - cf. MesNotificationsController côté backend. */
@Injectable({ providedIn: 'root' })
export class NotificationInterneService {
  private readonly base = `${environment.apiUrl}/espace-eleve/notifications`;

  constructor(private http: HttpClient) {}

  findMesNotifications(options?: {
    type?: TypeNotificationInterne;
    nonLues?: boolean;
    page?: number;
    size?: number;
  }): Observable<Page<NotificationInterneDto>> {
    let params = new HttpParams().set('page', options?.page ?? 0).set('size', options?.size ?? 15);
    if (options?.type) params = params.set('type', options.type);
    if (options?.nonLues) params = params.set('nonLues', options.nonLues);
    return this.http.get<Page<NotificationInterneDto>>(this.base, { params });
  }

  compterNonLues(): Observable<number> {
    return this.http.get<number>(`${this.base}/non-lues/count`);
  }

  marquerLue(id: string): Observable<NotificationInterneDto> {
    return this.http.post<NotificationInterneDto>(`${this.base}/${id}/lue`, {});
  }

  marquerToutLu(): Observable<void> {
    return this.http.post<void>(`${this.base}/tout-lire`, {});
  }
}
