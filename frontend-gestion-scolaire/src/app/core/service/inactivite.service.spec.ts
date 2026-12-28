import { TestBed, fakeAsync, tick, discardPeriodicTasks } from '@angular/core/testing';
import { BehaviorSubject, of } from 'rxjs';
import Swal from 'sweetalert2';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';
import { EtablissementService } from './etablissement.service';
import { AVERTISSEMENT_AVANT_MS, InactiviteService } from './inactivite.service';
import { providersDeTest } from '../../../testing/providers-de-test';

/** Étape 7 : délai d'inactivité réglable, avertissement 2 min avant la déconnexion. */
describe('@etape-7 InactiviteService - délai réglable et avertissement', () => {
  let auth: { session$: BehaviorSubject<{ userId: string } | null>; estConnecte: boolean; logout: jasmine.Spy };

  function configurer(delaiInactiviteMinutes: number) {
    auth = { session$: new BehaviorSubject<{ userId: string } | null>(null), estConnecte: true, logout: jasmine.createSpy('logout') };
    const etablissement = jasmine.createSpyObj('EtablissementService', ['profil']);
    etablissement.profil.and.returnValue(
      of({ profil: 'SECONDAIRE', cyclesAutorises: [], modulesActifs: [], libelles: {}, delaiInactiviteMinutes })
    );
    TestBed.configureTestingModule({
      providers: [
        ...providersDeTest,
        { provide: AuthService, useValue: auth },
        { provide: EtablissementService, useValue: etablissement },
        { provide: Router, useValue: { navigate: jasmine.createSpy('navigate').and.resolveTo(true) } },
      ],
    });
    spyOn(Swal, 'fire').and.returnValue(Promise.resolve({} as never));
    spyOn(Swal, 'close');
    return TestBed.inject(InactiviteService);
  }

  it('avertit 2 min avant et déconnecte au délai réglé (15 min)', fakeAsync(() => {
    const service = configurer(15);
    auth.session$.next({ userId: 'u1' });
    expect(service.delaiMs).toBe(15 * 60 * 1000);

    tick(15 * 60 * 1000 - AVERTISSEMENT_AVANT_MS - 1);
    expect(Swal.fire).not.toHaveBeenCalled();
    tick(1);
    expect(Swal.fire).toHaveBeenCalledWith(jasmine.objectContaining({ title: 'Vous allez être déconnecté' }));
    expect(auth.logout).not.toHaveBeenCalled();

    tick(AVERTISSEMENT_AVANT_MS);
    expect(auth.logout).toHaveBeenCalled();
    discardPeriodicTasks();
  }));

  it('une activité pendant l’avertissement ferme la fenêtre et relance le délai', fakeAsync(() => {
    configurer(15);
    auth.session$.next({ userId: 'u1' });
    tick(14 * 60 * 1000);
    document.dispatchEvent(new Event('keydown'));
    expect(Swal.close).toHaveBeenCalled();
    tick(AVERTISSEMENT_AVANT_MS);
    expect(auth.logout).not.toHaveBeenCalled();
    tick(15 * 60 * 1000);
    expect(auth.logout).toHaveBeenCalled();
    discardPeriodicTasks();
  }));
});
