import { HttpTestingController } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Role } from '../../core/models/api/enums';
import { AuthService } from '../../core/service/auth.service';
import { of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { MENU_UNIVERSITE, menuUniversite } from '../menu-universite';
import { DroitsComponent } from './droits.component';
import { Droit, DroitDto, DroitsDto, basculer } from './droits.model';
import { DroitsService } from './droits.service';

const VOIR: DroitDto = { code: 'FINANCES_VOIR', libelle: 'Voir les paiements', suppose: [] };
const ENCAISSER: DroitDto = { code: 'PAIEMENTS_ENCAISSER', libelle: 'Encaisser', suppose: ['FINANCES_VOIR'] };

function vue(): DroitsDto {
  return {
    modules: [{ nom: 'Finances', droits: [VOIR, ENCAISSER] }],
    roles: [
      { id: null, base: Role.SECRETARIAT, nom: null, droits: ['FINANCES_VOIR'], comptes: 1 },
      { id: null, base: Role.RESPONSABLE_PEDAGOGIQUE, nom: null, droits: [], comptes: 0 },
      { id: 'r1', base: Role.SECRETARIAT, nom: 'Caissier', droits: ['FINANCES_VOIR', 'PAIEMENTS_ENCAISSER'], comptes: 0 },
    ],
    comptes: [{ id: 'u1', nom: 'Awa Diarra', login: 'awa', base: Role.SECRETARIAT, roleId: null }],
    temporaires: [],
  };
}

describe('Droits réglables', () => {
  it('coche ce que le droit suppose et décoche ce qui en dépend', () => {
    const coche = basculer(new Set<Droit>(), ENCAISSER, [VOIR, ENCAISSER]);
    expect([...coche].sort()).toEqual(['FINANCES_VOIR', 'PAIEMENTS_ENCAISSER']);
    expect(basculer(coche, VOIR, [VOIR, ENCAISSER]).size).toBe(0);
  });

  it('ne montre dans le menu que ce que le compte peut ouvrir', () => {
    const menu = menuUniversite(Role.SECRETARIAT, (d) => d === 'FINANCES_VOIR');
    const chemins = menu.map((m) => m.path);
    expect(chemins).toContain('/universite/caisse');
    expect(chemins).not.toContain('/universite/etats-vacation');
    expect(chemins).not.toContain('/universite/droits');
    expect(menu.map((m) => m.title)).not.toContain('STAGES ET MÉMOIRES');
    expect(menu.map((m) => m.title)).toEqual(['UNIVERSITÉ', 'Tableau de bord', 'FINANCES', 'Paiements et impayés', 'Caisse', 'Bourses et remises', 'Paiements mobiles', 'Export comptable']);
    const tous = menuUniversite(Role.SECRETARIAT, () => true).map((m) => m.path);
    expect(tous).not.toContain('/ecole/utilisateurs');
    expect(MENU_UNIVERSITE.map((m) => m.path).filter((p) => p && !tous.includes(p))).withContext('réservés à la direction').toEqual([
      '/universite/regles-evaluation', '/universite/reglages-finances', '/ecole/utilisateurs', '/universite/droits', '/universite/securite', '/universite/sessions',
    ]);
    expect(menuUniversite(Role.ADMINISTRATEUR, () => true).map((m) => m.path)).toContain('/universite/droits');
  });

  it('lit les droits une fois, sans rien demander pour la direction', () => {
    const session = { role: Role.SECRETARIAT, userId: 'u1' };
    TestBed.configureTestingModule({ providers: [...providersDeTest, { provide: AuthService, useValue: { sessionValue: session, session$: of(session) } }] });
    const service = TestBed.inject(DroitsService);
    const http = TestBed.inject(HttpTestingController);
    service.charger().subscribe();
    service.charger().subscribe();
    http.expectOne((r) => r.url.endsWith('/universite/mes-droits')).flush(['FINANCES_VOIR']);
    expect(service.peut('FINANCES_VOIR')).toBeTrue();
    expect(service.peut('PAIEMENTS_ENCAISSER')).toBeFalse();
    session.role = Role.ADMINISTRATEUR;
    expect(service.peut('PAIEMENTS_ENCAISSER')).toBeTrue();
    service.charger().subscribe();
    http.verify();
  });

  it('un nouveau rôle part des droits du rôle de base', () => {
    TestBed.configureTestingModule({ imports: [DroitsComponent], providers: [...providersDeTest, { provide: DroitsService, useValue: { vue: () => of(vue()) } }] });
    const fixture = TestBed.createComponent(DroitsComponent);
    fixture.detectChanges();
    const composant = fixture.componentInstance;
    composant.creer();
    expect([...composant.choix]).toEqual(['FINANCES_VOIR']);
    expect(composant.nouveau).toBeTrue();
    composant.partirDe(Role.RESPONSABLE_PEDAGOGIQUE);
    expect(composant.choix.size).toBe(0);
    composant.choisir(composant.vue!.roles[2]);
    expect(composant.nouveau).toBeFalse();
    expect(composant.modifie).toBeFalse();
  });
});
