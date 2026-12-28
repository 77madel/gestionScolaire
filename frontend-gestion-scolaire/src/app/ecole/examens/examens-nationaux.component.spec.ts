import { TestBed } from '@angular/core/testing';
import { Route } from '@angular/router';
import { BehaviorSubject, Observable, firstValueFrom, isObservable, of } from 'rxjs';
import {
  AnneeScolaireService,
  AuthService,
  CandidatExamenDto,
  EtablissementService,
  ExamenNationalService,
  Module,
  ProfilEtablissementDto,
  moduleGuard,
} from '@core';
import { providersDeTest } from '../../../testing/providers-de-test';
import { ExamensNationauxComponent } from './examens-nationaux.component';

function profil(modulesActifs: Module[]): ProfilEtablissementDto {
  return { profil: 'FONDAMENTAL_SECONDAIRE', cyclesAutorises: [], modulesActifs, libelles: {} };
}

/** Étape 5 : saisie des résultats du DEF et du BAC, visible seulement si le module est actif. */
describe('@etape-5 Examens nationaux (DEF, BAC)', () => {
  let examenService: jasmine.SpyObj<ExamenNationalService>;
  const candidat = (): CandidatExamenDto => ({
    eleveId: 'e1', matricule: 'M1', nom: 'Diarra', prenom: 'Awa', classe: '9e A', resultat: null,
  });

  function configurer(modules: Module[]) {
    examenService = jasmine.createSpyObj('ExamenNationalService', ['candidats', 'saisirResultat']);
    examenService.candidats.and.returnValue(of([candidat()]));
    examenService.saisirResultat.and.callFake((_e, eleveId) => of({ ...candidat(), eleveId, resultat: 'ADMIS' }));
    const etablissementService = jasmine.createSpyObj('EtablissementService', ['profil']);
    etablissementService.profil.and.returnValue(of(profil(modules)));
    const annees = jasmine.createSpyObj('AnneeScolaireService', ['findActive']);
    annees.findActive.and.returnValue(of({ id: 'a1' }));
    TestBed.configureTestingModule({
      imports: [ExamensNationauxComponent],
      providers: [
        ...providersDeTest,
        { provide: ExamenNationalService, useValue: examenService },
        { provide: EtablissementService, useValue: etablissementService },
        { provide: AnneeScolaireService, useValue: annees },
        { provide: AuthService, useValue: { session$: new BehaviorSubject({ userId: 'u1' }) } },
      ],
    });
  }

  async function garder(modules: Module[]): Promise<boolean> {
    const route: Route = { path: 'ecole/examens', data: { modules } };
    const r = TestBed.runInInjectionContext(() => moduleGuard(route, [])) as boolean | Observable<boolean>;
    return isObservable(r) ? firstValueFrom(r) : r;
  }

  it('un groupe scolaire gère le DEF et le BAC', () => {
    configurer(['EXAMEN_DEF', 'EXAMEN_BAC']);
    const fixture = TestBed.createComponent(ExamensNationauxComponent);
    fixture.detectChanges();
    expect(fixture.componentInstance.examens).toEqual(['DEF', 'BAC']);
    expect(examenService.candidats).toHaveBeenCalledWith('DEF', 'a1');
    expect(fixture.nativeElement.textContent).toContain('Diarra');
  });

  it('un lycée ne voit que le BAC', () => {
    configurer(['NOTES_TRIMESTRIELLES', 'EXAMEN_BAC']);
    const fixture = TestBed.createComponent(ExamensNationauxComponent);
    fixture.detectChanges();
    expect(fixture.componentInstance.examens).toEqual(['BAC']);
    expect(examenService.candidats).toHaveBeenCalledWith('BAC', 'a1');
  });

  it('saisir « Admis » enregistre le résultat du candidat', () => {
    configurer(['EXAMEN_DEF']);
    const fixture = TestBed.createComponent(ExamensNationauxComponent);
    fixture.detectChanges();
    const c = fixture.componentInstance.candidats[0];
    fixture.componentInstance.saisir(c, 'ADMIS');
    expect(examenService.saisirResultat).toHaveBeenCalledWith('DEF', 'e1', 'a1', 'ADMIS');
    expect(c.resultat).toBe('ADMIS');
    expect(fixture.componentInstance.nombreSaisis).toBe(1);
  });

  it('la page des examens n’existe pas pour une université', async () => {
    configurer(['LMD']);
    expect(await garder(['EXAMEN_DEF', 'EXAMEN_BAC'])).toBeFalse();
  });

  it('elle existe dès que l’un des deux examens est actif', async () => {
    configurer(['EXAMEN_DEF']);
    expect(await garder(['EXAMEN_DEF', 'EXAMEN_BAC'])).toBeTrue();
  });
});
