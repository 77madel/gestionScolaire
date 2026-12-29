import { HTTP_INTERCEPTORS, HttpClient, provideHttpClient, withInterceptorsFromDi } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom, of } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthService } from '../service/auth.service';
import { ErrorInterceptor } from './error.interceptor';

describe('Message affiché quand le serveur refuse', () => {
  const url = `${environment.apiUrl}/essai`;
  let http: HttpClient;
  let serveur: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptorsFromDi()), provideHttpClientTesting(),
        { provide: HTTP_INTERCEPTORS, useClass: ErrorInterceptor, multi: true },
        { provide: AuthService, useValue: { refresh: () => of({ token: 'neuf' }), logout: () => undefined } },
        { provide: Router, useValue: { navigate: () => undefined } },
      ],
    });
    http = TestBed.inject(HttpClient);
    serveur = TestBed.inject(HttpTestingController);
  });

  const refus = { status: 409, statusText: 'Conflict' };
  const message = (reponse: Promise<unknown>) => reponse.then(() => 'aucun refus', (e: Error) => e.message);

  it('reprend la raison du serveur, même après le renouvellement de la session', async () => {
    const recu = message(firstValueFrom(http.get(url)));
    serveur.expectOne(url).flush({ message: 'Jeton expiré' }, { status: 401, statusText: 'Unauthorized' });
    serveur.expectOne(url).flush({ message: 'La caisse est fermée.' }, refus);
    expect(await recu).toBe('La caisse est fermée.');
  });

  it('lit la raison quand la réponse attendue était un fichier', async () => {
    const recu = message(firstValueFrom(http.get(url, { responseType: 'blob' })));
    serveur.expectOne(url).flush(new Blob([JSON.stringify({ message: 'Aucune note publiée.' })]), refus);
    expect(await recu).toBe('Aucune note publiée.');
  });

  it("n'affiche jamais de texte technique", async () => {
    const panne = message(firstValueFrom(http.get(url)));
    serveur.expectOne(url).flush('<html>', { status: 500, statusText: 'Internal Server Error' });
    expect(await panne).toBe('Une erreur est survenue. Réessayez dans un instant.');
    const coupure = message(firstValueFrom(http.get(url)));
    serveur.expectOne(url).error(new ProgressEvent('error'));
    expect(await coupure).toBe('Le serveur ne répond pas. Vérifiez votre connexion.');
  });
});
