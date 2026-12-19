import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { AuthService, DemandeTransfertEleveService, EleveDto, EleveService, EtablissementService } from '@core';
import { providersDeTest } from '../../../../testing/providers-de-test';
import { TransfertEleveListComponent } from './transfert-eleve-list.component';

/** Étape 6 (S2) : seules les destinations qui accueillent le cycle de l'élève sont proposées. */
describe('@etape-6 TransfertEleveListComponent - destinations selon le cycle', () => {
  it('propose les destinations filtrées par le serveur pour l’élève choisi', () => {
    const etablissementService = jasmine.createSpyObj('EtablissementService', ['annuaire']);
    etablissementService.annuaire.and.callFake((eleveId?: string) =>
      of(eleveId ? [{ id: 'l2', nom: 'Lycée Ba' }] : [{ id: 'l2', nom: 'Lycée Ba' }, { id: 'u1', nom: 'Université' }])
    );
    const transferts = jasmine.createSpyObj('DemandeTransfertEleveService', ['sortantes', 'entrantes', 'proposer']);
    transferts.sortantes.and.returnValue(of([]));
    transferts.entrantes.and.returnValue(of([]));
    TestBed.configureTestingModule({
      imports: [TransfertEleveListComponent],
      providers: [
        ...providersDeTest,
        { provide: EtablissementService, useValue: etablissementService },
        { provide: DemandeTransfertEleveService, useValue: transferts },
        { provide: EleveService, useValue: jasmine.createSpyObj('EleveService', ['findAll']) },
        { provide: AuthService, useValue: { sessionValue: { userId: 'u' } } },
      ],
    });
    const fixture = TestBed.createComponent(TransfertEleveListComponent);
    fixture.detectChanges();

    fixture.componentInstance.selectionnerEleve({ id: 'e1', nom: 'Keita', prenom: 'Oumou' } as EleveDto);
    fixture.detectChanges();

    expect(etablissementService.annuaire).toHaveBeenCalledWith('e1');
    const options = Array.from(fixture.nativeElement.querySelectorAll('select option')) as HTMLOptionElement[];
    const noms = options.map((o) => o.textContent?.trim());
    expect(noms).toContain('Lycée Ba');
    expect(noms).not.toContain('Université');
  });
});
