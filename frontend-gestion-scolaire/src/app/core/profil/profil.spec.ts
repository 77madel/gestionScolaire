import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Route } from '@angular/router';
import { BehaviorSubject, Observable, firstValueFrom, isObservable, of, throwError } from 'rxjs';
import { AuthService } from '../service/auth.service';
import { EtablissementService } from '../service/etablissement.service';
import { ProfilService } from '../service/profil.service';
import { moduleGuard } from '../guard/module.guard';
import { SiModuleDirective } from './si-module.directive';
import { LibellePipe } from './libelle.pipe';
import { ProfilEtablissementDto } from '../models/api/profil.model';
import { Role } from '../models/api/enums';
import { providersDeTest } from '../../../testing/providers-de-test';

const LYCEE: ProfilEtablissementDto = {
  profil: 'SECONDAIRE',
  cyclesAutorises: ['SECONDAIRE'],
  modulesActifs: ['NOTES_TRIMESTRIELLES', 'EXAMEN_BAC'],
  libelles: { eleve: 'élève', eleves: 'élèves', classe: 'classe', classes: 'classes', carte: 'carte de lycéen' },
};

const UNIVERSITE: ProfilEtablissementDto = {
  profil: 'UNIVERSITE',
  cyclesAutorises: ['UNIVERSITE'],
  modulesActifs: ['LMD'],
  libelles: { eleve: 'étudiant', eleves: 'étudiants', classe: 'groupe', classes: 'groupes', carte: "carte d'étudiant" },
};

@Component({
  standalone: true,
  imports: [SiModuleDirective, LibellePipe],
  template: `<p id="bac" *siModule="'EXAMEN_BAC'">BAC</p>
    <p id="lmd" *siModule="'LMD'">LMD</p>
    <span id="titre">{{ 'eleves' | libelle: true }}</span>`,
})
class HoteDeTest {}

describe('@etape-2 Profil d’établissement : modules et libellés', () => {
  let session$: BehaviorSubject<{ userId: string } | null>;
  let etablissementService: jasmine.SpyObj<EtablissementService>;

  function configurer(profil: ProfilEtablissementDto | 'erreur') {
    session$ = new BehaviorSubject<{ userId: string } | null>({ userId: 'u1' });
    etablissementService = jasmine.createSpyObj('EtablissementService', ['profil']);
    etablissementService.profil.and.returnValue(profil === 'erreur' ? throwError(() => new Error('403')) : of(profil));
    TestBed.configureTestingModule({
      imports: [HoteDeTest],
      providers: [
        ...providersDeTest,
        { provide: EtablissementService, useValue: etablissementService },
        { provide: AuthService, useValue: { session$ } },
      ],
    });
  }

  async function garder(module?: string): Promise<boolean> {
    const route: Route = { path: 'x', data: module ? { module } : {} };
    const resultat = TestBed.runInInjectionContext(() => moduleGuard(route, [])) as boolean | Observable<boolean>;
    return isObservable(resultat) ? firstValueFrom(resultat) : resultat;
  }

  it('charge le profil une seule fois et le recharge après un changement de compte', async () => {
    configurer(LYCEE);
    const service = TestBed.inject(ProfilService);
    await firstValueFrom(service.charger());
    await firstValueFrom(service.moduleActif$('EXAMEN_BAC'));
    expect(etablissementService.profil).toHaveBeenCalledTimes(1);

    session$.next({ userId: 'u2' });
    expect(service.profil()).toBeNull();
    await firstValueFrom(service.charger());
    expect(etablissementService.profil).toHaveBeenCalledTimes(2);
  });

  it('le garde laisse passer le BAC dans un lycée et bloque le LMD', async () => {
    configurer(LYCEE);
    expect(await garder('EXAMEN_BAC')).toBeTrue();
    expect(await garder('LMD')).toBeFalse();
    expect(await garder()).toBeTrue();
  });

  it('sans profil (erreur ou compte plateforme) aucun module n’est actif', async () => {
    configurer('erreur');
    expect(await garder('EXAMEN_BAC')).toBeFalse();
    expect(TestBed.inject(ProfilService).libelle('eleve')).toBe('élève');
  });

  it('le nom des rôles suit l’établissement', async () => {
    configurer(UNIVERSITE);
    const service = TestBed.inject(ProfilService);
    expect(service.nomRole(Role.ELEVE)).toBe('Élève');
    await firstValueFrom(service.charger());
    expect([Role.ELEVE, Role.PARENT, Role.ENSEIGNANT].map((r) => service.nomRole(r))).toEqual(['Étudiant', 'Garant', 'Enseignant']);
  });

  it('*siModule et le pipe libelle suivent le profil du lycée', () => {
    configurer(LYCEE);
    const fixture = TestBed.createComponent(HoteDeTest);
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('#bac')).not.toBeNull();
    expect(el.querySelector('#lmd')).toBeNull();
    expect(el.querySelector('#titre')?.textContent).toBe('Élèves');
  });

  it('une université affiche le LMD et parle d’étudiants', () => {
    configurer(UNIVERSITE);
    const fixture = TestBed.createComponent(HoteDeTest);
    fixture.detectChanges();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('#bac')).toBeNull();
    expect(el.querySelector('#lmd')).not.toBeNull();
    expect(el.querySelector('#titre')?.textContent).toBe('Étudiants');
  });
});
