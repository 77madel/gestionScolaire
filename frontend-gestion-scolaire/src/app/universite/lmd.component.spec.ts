import { TestBed } from '@angular/core/testing';
import { Route } from '@angular/router';
import { BehaviorSubject, Observable, firstValueFrom, isObservable, of } from 'rxjs';
import {
  AnneeScolaireService,
  AuthService,
  ClasseService,
  EtablissementService,
  LmdService,
  NiveauService,
  ProfilEtablissementDto,
  ResultatSemestreLmd,
  SemestreLmd,
  moduleGuard,
} from '@core';
import { providersDeTest } from '../../testing/providers-de-test';
import { LmdComponent } from './lmd.component';

/** Étape 8 (S3) : module université - offre Licence 1 (S1, S2, 60 crédits), rattrapage, relevé. */
describe('@etape-8 Module université (LMD)', () => {
  let lmd: jasmine.SpyObj<LmdService>;

  const offre: SemestreLmd[] = [
    { id: 's1', numero: 1, code: 'S1', niveauId: 'l1', niveau: 'Licence 1', creditsTotal: 30,
      ues: [{ id: 'u1', code: 'UE1', libelle: 'Algorithmique', credits: 30, ecues: [{ id: 'e1', libelle: 'Algo 1', coefficient: 1 }] }] },
    { id: 's2', numero: 2, code: 'S2', niveauId: 'l1', niveau: 'Licence 1', creditsTotal: 30,
      ues: [{ id: 'u2', code: 'UE2', libelle: 'Programmation', credits: 30, ecues: [{ id: 'e2', libelle: 'Java', coefficient: 1 }] }] },
  ];
  const resultat: ResultatSemestreLmd = {
    moyenne: 8, creditsTotal: 30, creditsAcquis: 0, complet: true, valide: false, parCompensation: false,
    rattrapageOuvert: true, uesARattraper: ['UE1'], ues: [],
  };

  function profil(profilEtab: ProfilEtablissementDto['profil'], modulesActifs: ProfilEtablissementDto['modulesActifs']): ProfilEtablissementDto {
    return { profil: profilEtab, cyclesAutorises: [], modulesActifs, libelles: {} };
  }

  function configurer(p: ProfilEtablissementDto) {
    lmd = jasmine.createSpyObj('LmdService', ['parcours', 'parametres', 'offre', 'grille', 'saisirNote', 'resultats', 'releve', 'progression']);
    lmd.parcours.and.returnValue(of([{ id: 'p1', domaine: 'Sciences', mention: 'Informatique', libelle: 'Génie logiciel', groupes: [] }]));
    lmd.parametres.and.returnValue(of({ seuilValidation: 10, compensation: true, regleRattrapage: 'MEILLEURE_NOTE', detteCreditsMax: 15 }));
    lmd.offre.and.returnValue(of(offre));
    lmd.grille.and.returnValue(of([{ eleveId: 'a', matricule: 'C-1', nom: 'Diarra', prenom: 'Awa', groupe: 'L1 A', valeur: null, saisieAutorisee: true }]));
    lmd.saisirNote.and.returnValue(of({ eleveId: 'a', matricule: 'C-1', nom: 'Diarra', prenom: 'Awa', groupe: null, valeur: 14, saisieAutorisee: true }));
    lmd.resultats.and.returnValue(of([{ eleveId: 'a', matricule: 'C-1', nom: 'Diarra', prenom: 'Awa', groupe: 'L1 A', resultat }]));
    const annees = jasmine.createSpyObj('AnneeScolaireService', ['findActive']);
    annees.findActive.and.returnValue(of({ id: 'an1', libelle: '2025-2026' }));
    const niveaux = jasmine.createSpyObj('NiveauService', ['findAll']);
    niveaux.findAll.and.returnValue(of([{ id: 'l1', libelle: 'Licence 1', ordre: 13, cycle: 'UNIVERSITE' }]));
    const classes = jasmine.createSpyObj('ClasseService', ['findByAnneeScolaire']);
    classes.findByAnneeScolaire.and.returnValue(of({ content: [] }));
    const etablissement = jasmine.createSpyObj('EtablissementService', ['profil']);
    etablissement.profil.and.returnValue(of(p));
    TestBed.configureTestingModule({
      imports: [LmdComponent],
      providers: [
        ...providersDeTest,
        { provide: LmdService, useValue: lmd },
        { provide: AnneeScolaireService, useValue: annees },
        { provide: NiveauService, useValue: niveaux },
        { provide: ClasseService, useValue: classes },
        { provide: EtablissementService, useValue: etablissement },
        { provide: AuthService, useValue: { session$: new BehaviorSubject({ userId: 'u1' }) } },
      ],
    });
  }

  async function garder(): Promise<boolean> {
    const route: Route = { path: 'ecole/universite', data: { modules: ['LMD'] } };
    const r = TestBed.runInInjectionContext(() => moduleGuard(route, [])) as boolean | Observable<boolean>;
    return isObservable(r) ? firstValueFrom(r) : r;
  }

  it('affiche la Licence 1 avec ses semestres S1 et S2 et 60 crédits', () => {
    configurer(profil('UNIVERSITE', ['LMD']));
    const fixture = TestBed.createComponent(LmdComponent);
    fixture.detectChanges();
    const texte: string = fixture.nativeElement.textContent;
    expect(lmd.offre).toHaveBeenCalledWith('p1');
    expect(fixture.nativeElement.querySelector('[data-semestre="S1"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-semestre="S2"]')).toBeTruthy();
    expect(texte).toContain('Licence 1 : 60 crédits sur 60');
  });

  it('montre les UE à rattraper et enregistre une note de rattrapage', () => {
    configurer(profil('UNIVERSITE', ['LMD']));
    const fixture = TestBed.createComponent(LmdComponent);
    fixture.detectChanges();
    const c = fixture.componentInstance;
    c.ouvrir('resultats');
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Rattrapage : UE1');

    c.session = 'RATTRAPAGE';
    c.ouvrir('notes');
    fixture.detectChanges();
    c.enregistrerNote(c.grille[0], '14');
    expect(lmd.saisirNote).toHaveBeenCalledWith({ ecueId: 'e1', eleveId: 'a', anneeScolaireId: 'an1', session: 'RATTRAPAGE', valeur: 14 });
    c.enregistrerNote(c.grille[0], '25');
    expect(c.erreur).toContain('sur 20');
  });

  it('la route université est refusée à un lycée et ouverte à une université', async () => {
    configurer(profil('SECONDAIRE', ['NOTES_TRIMESTRIELLES', 'EXAMEN_BAC']));
    expect(await garder()).toBeFalse();
    TestBed.resetTestingModule();
    configurer(profil('UNIVERSITE', ['LMD']));
    expect(await garder()).toBeTrue();
  });
});
