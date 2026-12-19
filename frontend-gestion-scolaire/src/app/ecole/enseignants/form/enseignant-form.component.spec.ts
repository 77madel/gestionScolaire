import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import { EnseignantService } from '@core';
import { providersDeTest } from '../../../../testing/providers-de-test';
import { EnseignantFormComponent } from './enseignant-form.component';

/**
 * Point resté ouvert au récapitulatif : la charge horaire max saisie doit être réaffichée quand
 * on rouvre la fiche en modification (pendant serveur : ChargeHoraireEnseignantTest).
 */
describe('@etape-0 EnseignantFormComponent - charge horaire max', () => {
  function creer(volumeHoraireMax: number | null) {
    const enseignantService = jasmine.createSpyObj('EnseignantService', ['findById', 'update', 'creerAvecCompte']);
    enseignantService.findById.and.returnValue(of({
      id: 'e1', matriculeEnseignant: 'ENS-1', nom: 'Traoré', prenom: 'Awa', specialite: '', telephone: '',
      email: 'a@b.ml', dateEmbauche: null, statut: 'ACTIF', volumeHoraireMax,
    }));
    TestBed.configureTestingModule({
      imports: [EnseignantFormComponent],
      providers: [
        ...providersDeTest,
        { provide: EnseignantService, useValue: enseignantService },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'e1' }) } } },
      ],
    });
    const fixture = TestBed.createComponent(EnseignantFormComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('réaffiche la charge horaire max enregistrée', () => {
    expect(creer(18).form.get('volumeHoraireMax')?.value).toBe(18);
  });

  it('laisse le champ vide quand aucune limite n’est enregistrée', () => {
    expect(creer(null).form.get('volumeHoraireMax')?.value).toBe('');
  });
});
