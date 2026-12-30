import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Route, convertToParamMap } from '@angular/router';
import { Observable, firstValueFrom, isObservable, of, throwError } from 'rxjs';
import { AuthService, ProfilService, Role } from '@core';
import { providersDeTest } from '../../testing/providers-de-test';
import { SidebarComponent } from '../layout/sidebar/sidebar.component';
import { SidebarService } from '../layout/sidebar/sidebar.service';
import { ReglesEvaluationDto } from './evaluations/evaluations.model';
import { MaquetteDetailComponent } from './maquettes/maquette-detail.component';
import { TableauDeBordUniversiteComponent } from './tableau-de-bord/tableau-de-bord-universite.component';
import { APP_ROUTE } from '../app.routes';
import { bibliothecaireGuard, universiteGuard } from './universite.guard';
import { BIBLIOTHEQUE_ROUTE } from './universite.routes';
import { MENU_BIBLIOTHECAIRE } from './menu-universite';
import { destinationParDefautPourRole } from '../core/utils/role-redirect.util';
import { MaquetteDto, StatutMaquette, TableauBordUniversiteDto } from './universite.model';
import { DroitsService } from './droits/droits.service';
import { UniversiteService } from './universite.service';

const REGLES: ReglesEvaluationDto = {
  creditsParSemestre: 30, poidsControleContinu: 40, poidsExamen: 60, seuilValidation: 10, noteEliminatoire: null,
  compensationDansUe: true, compensationEntreUe: false, moyenneUeMinimum: null, absenceJustifiee: 'A_REMPLACER', ecConserves: true,
  rattrapageRemplace: 'EXAMEN', noteRetenue: 'MEILLEURE', creditsDetteMax: 0, arrondi: 'CENTIEME',
  prerequisBloquants: false,
};

const ROUTE: Route = { path: 'dashboard', data: { module: 'LMD' } };

function session(role: Role) {
  return { sessionValue: { userId: 'u1', role }, session$: of({ userId: 'u1', role }) };
}

function maquette(statut: StatutMaquette, anomalies: string[] = []): MaquetteDto {
  return {
    id: 'm1',
    formation: {
      id: 'f1', uniteId: 'd1', uniteIntitule: 'Informatique', code: 'LINFO', intitule: 'Licence en informatique',
      diplome: 'LICENCE', domaine: null, mention: null, specialite: null, nombreSemestres: 1, archivee: false,
    },
    version: 1,
    statut,
    regles: { promotion: '2026-2027', evaluation: REGLES },
    semestres: [{ numero: 1, credits: 30, heuresTotal: 0, ues: [] }],
    creditsTotal: 30, heuresTotal: 0, anomalies,
    soumisePar: null, soumiseLe: null, valideePar: null, valideeLe: null, motifRetour: null,
  };
}

describe('Espace université', () => {
  describe('garde des routes', () => {
    async function ouvert(sessionValue: unknown, lmd: boolean, route = ROUTE): Promise<{ ouvert: boolean; appels: number }> {
      const profil = jasmine.createSpyObj('ProfilService', ['charger', 'moduleActif']);
      profil.charger.and.returnValue(of(null));
      profil.moduleActif.and.returnValue(lmd);
      TestBed.configureTestingModule({
        providers: [
          { provide: AuthService, useValue: { sessionValue } },
          { provide: ProfilService, useValue: profil },
          { provide: DroitsService, useValue: { charger: () => of(undefined) } },
        ],
      });
      const r = TestBed.runInInjectionContext(() => universiteGuard(route, [])) as boolean | Observable<boolean>;
      return { ouvert: isObservable(r) ? await firstValueFrom(r) : r, appels: profil.charger.calls.count() };
    }

    it('ouvre le tableau de bord université à une université', async () => {
      expect((await ouvert({ userId: 'u1' }, true)).ouvert).toBeTrue();
    });

    it('laisse une école sur son tableau de bord', async () => {
      expect((await ouvert({ userId: 'u1' }, false)).ouvert).toBeFalse();
    });

    it('laisse une école sur ses pages même si la route ne déclare pas le module', async () => {
      expect((await ouvert({ userId: 'u1' }, false, { path: 'ecole/eleves' })).ouvert).toBeFalse();
    });

    it('sans session, ne demande rien au serveur', async () => {
      expect(await ouvert(null, true)).toEqual({ ouvert: false, appels: 0 });
    });
  });

  it('aucune redirection ne compte sur canMatch, que le routeur ignore alors', () => {
    const toutes = (routes: Route[]): Route[] => routes.flatMap((r) => [r, ...toutes(r.children ?? [])]);
    expect(toutes(APP_ROUTE).filter((r) => r.redirectTo !== undefined && r.canMatch)).toEqual([]);
  });

  describe('bibliothécaire', () => {
    const reserve = (role: Role) => {
      TestBed.resetTestingModule();
      TestBed.configureTestingModule({ providers: [{ provide: AuthService, useValue: session(role) }] });
      return TestBed.runInInjectionContext(() => bibliothecaireGuard(ROUTE, []));
    };

    it('a ses propres routes, que les autres comptes ne prennent pas', () => {
      expect(reserve(Role.BIBLIOTHECAIRE)).toBeTrue();
      expect(reserve(Role.SECRETARIAT)).toBeFalse();
    });

    it('arrive sur le catalogue, et chaque entrée de son menu mène à un de ses écrans', () => {
      expect(destinationParDefautPourRole(Role.BIBLIOTHECAIRE)).toBe('/universite/bibliotheque');
      const ecrans = BIBLIOTHEQUE_ROUTE.map((r) => '/universite/' + r.path);
      expect(MENU_BIBLIOTHECAIRE.filter((m) => m.path).every((m) => ecrans.includes(m.path))).toBeTrue();
    });
  });

  describe('menu', () => {
    function liens(lmd: boolean): string[] {
      const profil = { charger: () => of(null), moduleActif: (m: string) => lmd && m === 'LMD', nomDeMonRole: () => '' };
      const ecole = [{ path: '/ecole/bulletins', title: 'Bulletins', icon: 'file', class: '', groupTitle: false, badge: '', badgeClass: '', iconType: '', submenu: [] }];
      TestBed.configureTestingModule({
        imports: [SidebarComponent],
        providers: [
          ...providersDeTest,
          { provide: AuthService, useValue: session(Role.ADMINISTRATEUR) },
          { provide: ProfilService, useValue: profil },
          { provide: SidebarService, useValue: { getRouteInfo: () => of(ecole) } },
        ],
      });
      const fixture = TestBed.createComponent(SidebarComponent);
      fixture.detectChanges();
      return fixture.componentInstance.sidebarItems.map((i) => i.path);
    }

    it('une université a son propre menu', () => {
      const menu = liens(true);
      expect(menu).toContain('/universite/maquettes');
      expect(menu).not.toContain('/ecole/bulletins');
    });

    it('le menu des écoles ne change pas', () => {
      expect(liens(false)).toEqual(['/ecole/bulletins', '/guide']);
    });
  });

  function tableauDeBord(role: Role): HTMLElement {
    const donnees: TableauBordUniversiteDto = {
      universite: 'Université C', anneeAcademique: '2026-2027', etudiantsActifs: 1200, enseignants: 80, facultes: 2,
      departements: 5, formations: 1, maquettesValidees: 0, maquettesBrouillon: 0,
      formationsParDiplome: [{ diplome: 'LICENCE', nombre: 1 }], maquettesAValider: [],
      formationsSansMaquetteValidee: [maquette('BROUILLON').formation], candidaturesAExaminer: 3, inscriptionsEnAttente: 0, cartesAImprimer: 4,
    };
    TestBed.configureTestingModule({
      imports: [TableauDeBordUniversiteComponent],
      providers: [...providersDeTest, { provide: UniversiteService, useValue: { tableauBord: () => of(donnees) } }, { provide: AuthService, useValue: session(role) }],
    });
    const fixture = TestBed.createComponent(TableauDeBordUniversiteComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('le tableau de bord liste ce qui reste à faire', () => {
    const texte = tableauDeBord(Role.ADMINISTRATEUR).textContent;
    expect(texte).toContain('1200');
    expect(texte).toContain('4 carte(s) d\'étudiant à imprimer');
    expect(texte).toContain("Licence en informatique n'a pas encore de maquette validée");
  });

  it('sans droit, le tableau de bord ne mène à aucun écran', () => {
    const page = tableauDeBord(Role.SECRETARIAT);
    expect(page.textContent).toContain('1200');
    expect(page.textContent).toContain('Rien en attente');
    expect(page.querySelectorAll('.section-body a').length).toBe(0);
  });

  describe('maquette', () => {
    function boutons(m: MaquetteDto, peutComposer: boolean, peutValider: boolean) {
      TestBed.configureTestingModule({
        imports: [MaquetteDetailComponent],
        providers: [
          ...providersDeTest,
          { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({ id: 'm1' })) } },
          { provide: UniversiteService, useValue: { maquette: () => of(m), peutComposer, peutValider, enregistrerUe: () => throwError(() => new Error('Le code est déjà utilisé.')) } },
        ],
      });
      const fixture = TestBed.createComponent(MaquetteDetailComponent);
      fixture.detectChanges();
      const liste = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'));
      return { fixture, trouver: (texte: string) => liste.find((b) => b.textContent?.trim() === texte) };
    }

    it('ne se soumet pas tant qu’il reste des anomalies', () => {
      expect(boutons(maquette('BROUILLON', ['Semestre 1 : 24 crédits au lieu de 30.']), true, false).trouver('Soumettre')?.disabled).toBeTrue();
    });

    it('validée, elle ne se modifie plus mais se duplique', () => {
      const { trouver } = boutons(maquette('VALIDEE'), true, true);
      expect(trouver('Ajouter une UE')).toBeUndefined();
      expect(trouver('Dupliquer')).toBeDefined();
    });

    it('soumise, seule la direction voit le bouton Valider', () => {
      expect(boutons(maquette('SOUMISE'), true, false).trouver('Valider')).toBeUndefined();
    });

    it('un refus du serveur garde la saisie ouverte', () => {
      const { fixture } = boutons(maquette('BROUILLON'), true, false);
      const page = fixture.componentInstance;
      page.ouvrirUe(1);
      page.enregistrerUe();
      expect(page.erreurSaisie).toBe('Le code est déjà utilisé.');
      expect(page.saisieUe).not.toBeNull();
    });
  });
});
