import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import { EtablissementService, NiveauService, ProfilEtablissementDto } from '@core';
import { providersDeTest } from '../../../../testing/providers-de-test';
import { NiveauFormComponent } from './niveau-form.component';

/** Étape 1 : le formulaire de niveau ne propose que les cycles du profil de l'établissement. */
describe('@etape-1 NiveauFormComponent - cycles du profil', () => {
  function creer(partiel: Pick<ProfilEtablissementDto, 'profil' | 'cyclesAutorises'>) {
    const profil: ProfilEtablissementDto = { modulesActifs: [], libelles: {}, ...partiel };
    const etablissementService = jasmine.createSpyObj('EtablissementService', ['profil']);
    etablissementService.profil.and.returnValue(of(profil));
    const niveauService = jasmine.createSpyObj('NiveauService', ['findById', 'create', 'update']);
    TestBed.configureTestingModule({
      imports: [NiveauFormComponent],
      providers: [
        ...providersDeTest,
        { provide: EtablissementService, useValue: etablissementService },
        { provide: NiveauService, useValue: niveauService },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'nouveau' }) } } },
      ],
    });
    const fixture = TestBed.createComponent(NiveauFormComponent);
    fixture.detectChanges();
    return fixture;
  }

  it("ne propose jamais l'université dans un établissement fondamental", () => {
    const fixture = creer({ profil: 'FONDAMENTAL', cyclesAutorises: ['FONDAMENTAL_2', 'FONDAMENTAL_1'] });
    const options = Array.from(fixture.nativeElement.querySelectorAll('select option')) as HTMLOptionElement[];
    const textes = options.map((o) => o.textContent || '');

    expect(fixture.componentInstance.cyclesAutorises).toEqual(['FONDAMENTAL_1', 'FONDAMENTAL_2']);
    expect(textes.some((t) => /Université/.test(t))).toBeFalse();
  });

  it('présélectionne le seul cycle possible pour un lycée', () => {
    const fixture = creer({ profil: 'SECONDAIRE', cyclesAutorises: ['SECONDAIRE'] });
    expect(fixture.componentInstance.form.value.cycle).toBe('SECONDAIRE');
  });

  it('rend le cycle obligatoire', () => {
    const fixture = creer({ profil: 'FONDAMENTAL_SECONDAIRE', cyclesAutorises: ['FONDAMENTAL_1', 'FONDAMENTAL_2', 'SECONDAIRE'] });
    expect(fixture.componentInstance.form.get('cycle')?.hasError('required')).toBeTrue();
  });
});
