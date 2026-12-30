import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Role } from '@core';
import { providersDeTest } from '../../../testing/providers-de-test';
import { DroitsEcoleComponent } from './droits-ecole.component';

describe('Rôles et droits', () => {
  it("un nouveau rôle n'a aucun droit coché d'avance", () => {
    TestBed.configureTestingModule({ providers: providersDeTest });
    const ecran = TestBed.createComponent(DroitsEcoleComponent);
    ecran.detectChanges();
    TestBed.inject(HttpTestingController).expectOne((r) => r.url.endsWith('/droits')).flush({
      modules: [{ nom: 'Finances', droits: [{ code: 'DEPENSES', libelle: 'Voir et saisir les dépenses', suppose: [] }] }],
      roles: [{ id: null, nom: null, role: Role.SECRETARIAT, droits: ['DEPENSES'], modifie: false, personnes: 1 }], personnes: [],
    });
    const c = ecran.componentInstance;
    expect(c.choix.size).toBe(1);
    c.creerRole();
    expect(c.nouveau).toBeTrue();
    expect(c.choix.size).toBe(0);
    c.basculer('DEPENSES');
    expect([...c.choix]).toEqual(['DEPENSES']);
  });
});
