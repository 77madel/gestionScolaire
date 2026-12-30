import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { Role } from '@core';
import { providersDeTest } from '../../../../testing/providers-de-test';
import { UtilisateurFormComponent } from './utilisateur-form.component';

describe("Fiche d'un compte", () => {
  it('envoie un rôle créé par la direction avec le type de compte dont il est parti', () => {
    TestBed.configureTestingModule({ providers: [...providersDeTest, { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({}) } } }] });
    const http = TestBed.inject(HttpTestingController);
    const ecran = TestBed.createComponent(UtilisateurFormComponent);
    ecran.detectChanges();
    http.expectOne((r) => r.url.endsWith('/etablissement/profil')).flush({ modulesActifs: [], libelles: {} });
    http.expectOne((r) => r.url.endsWith('/utilisateurs/roles-crees')).flush([{ id: 'r1', nom: 'Caissier', base: Role.ECONOME }]);
    ecran.detectChanges();
    expect(ecran.nativeElement.textContent).toContain('Caissier');

    const envoyer = (role: string): unknown => {
      ecran.componentInstance.form.patchValue({ nom: 'Konaté', prenom: 'Sira', login: 's.konate', email: 's@exemple.ml', role });
      ecran.componentInstance.enregistrer();
      const envoi = http.expectOne((r) => r.method === 'POST' && r.url.endsWith('/utilisateurs'));
      envoi.flush({ message: 'refus' }, { status: 409, statusText: 'Conflict' });
      return envoi.request.body;
    };
    expect(envoyer('r1')).toEqual(jasmine.objectContaining({ role: Role.ECONOME, roleCreeId: 'r1' }));
    expect(envoyer(Role.SECRETARIAT)).toEqual(jasmine.objectContaining({ role: Role.SECRETARIAT, roleCreeId: null }));
  });
});
