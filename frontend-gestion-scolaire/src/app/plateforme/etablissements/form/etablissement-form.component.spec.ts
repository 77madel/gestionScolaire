import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { EtablissementDto, EtablissementService } from '@core';
import { providersDeTest } from '../../../../testing/providers-de-test';
import { EtablissementFormComponent } from './etablissement-form.component';

/** Étape 1 : le profil est un choix obligatoire à la création d'un établissement. */
describe('@etape-1 EtablissementFormComponent - profil obligatoire', () => {
  let etablissementService: jasmine.SpyObj<EtablissementService>;

  function creer() {
    etablissementService = jasmine.createSpyObj('EtablissementService', ['creerAvecAdmin']);
    etablissementService.creerAvecAdmin.and.returnValue(of({} as EtablissementDto));
    TestBed.configureTestingModule({
      imports: [EtablissementFormComponent],
      providers: [...providersDeTest, { provide: EtablissementService, useValue: etablissementService }],
    });
    const fixture = TestBed.createComponent(EtablissementFormComponent);
    fixture.detectChanges();
    const composant = fixture.componentInstance;
    composant.form.patchValue({
      nomEtablissement: 'École Test', adminNom: 'Diarra', adminPrenom: 'Awa',
      adminLogin: 'awa.diarra', adminEmail: 'awa@ecole.ml',
    });
    return composant;
  }

  it("refuse d'inscrire un établissement sans profil", () => {
    const composant = creer();
    composant.enregistrer();
    expect(etablissementService.creerAvecAdmin).not.toHaveBeenCalled();
  });

  it('envoie le profil choisi', () => {
    const composant = creer();
    composant.form.patchValue({ profil: 'FONDAMENTAL_SECONDAIRE' });
    composant.enregistrer();
    expect(etablissementService.creerAvecAdmin).toHaveBeenCalledWith(
      jasmine.objectContaining({ profil: 'FONDAMENTAL_SECONDAIRE' }));
  });
});
