import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import {
  AnneeScolaireService,
  ClasseService,
  EnseignantService,
  EtablissementService,
  FiliereService,
  NiveauService,
  ProfilEtablissement,
  ProfilEtablissementDto,
  VitrineService,
} from '@core';
import { providersDeTest } from '../../testing/providers-de-test';
import { NiveauFormComponent } from './niveaux/form/niveau-form.component';
import { ClasseFormComponent } from './classes/form/classe-form.component';
import { TexteListeTabComponent } from './vitrine/texte-liste-tab/texte-liste-tab.component';
import { ChiffreCleTabComponent } from './vitrine/chiffre-cle-tab/chiffre-cle-tab.component';

/** Vocabulaire universitaire qui ne doit jamais apparaître hors d'une université (S1). */
const VOCABULAIRE_UNIVERSITAIRE = /\bUE\b|crédits?|semestre|ECTS|Licence|Master|DUT|\bL1\b|étudiant/i;

const PROFILS: Record<ProfilEtablissement, ProfilEtablissementDto> = {
  FONDAMENTAL: { profil: 'FONDAMENTAL', cyclesAutorises: ['FONDAMENTAL_1', 'FONDAMENTAL_2'], modulesActifs: [], libelles: {} },
  SECONDAIRE: { profil: 'SECONDAIRE', cyclesAutorises: ['SECONDAIRE'], modulesActifs: [], libelles: {} },
  FONDAMENTAL_SECONDAIRE: {
    profil: 'FONDAMENTAL_SECONDAIRE',
    cyclesAutorises: ['FONDAMENTAL_1', 'FONDAMENTAL_2', 'SECONDAIRE'],
    modulesActifs: [],
    libelles: {},
  },
  UNIVERSITE: { profil: 'UNIVERSITE', cyclesAutorises: ['UNIVERSITE'], modulesActifs: ['LMD'], libelles: {} },
};

/** Texte affiché, placeholders compris. */
function texteVisible(el: HTMLElement): string {
  const placeholders = Array.from(el.querySelectorAll('[placeholder]')).map((e) => e.getAttribute('placeholder'));
  return `${el.textContent} ${placeholders.join(' ')}`;
}

describe('@etape-3 Libellés et exemples de saisie selon le profil (S1)', () => {
  function configurer(profil: ProfilEtablissement) {
    const etablissementService = jasmine.createSpyObj('EtablissementService', ['profil']);
    etablissementService.profil.and.returnValue(of(PROFILS[profil]));
    const vitrineService = jasmine.createSpyObj('VitrineService', ['findAllFormations', 'findAllAtouts', 'findAllChiffresCles']);
    vitrineService.findAllFormations.and.returnValue(of([]));
    vitrineService.findAllAtouts.and.returnValue(of([]));
    vitrineService.findAllChiffresCles.and.returnValue(of([]));
    const vide = (nom: string, methodes: string[], valeur: unknown) => {
      const espion = jasmine.createSpyObj(nom, methodes);
      methodes.forEach((m) => espion[m].and.returnValue(of(valeur)));
      return espion;
    };
    TestBed.configureTestingModule({
      providers: [
        ...providersDeTest,
        { provide: EtablissementService, useValue: etablissementService },
        { provide: VitrineService, useValue: vitrineService },
        { provide: NiveauService, useValue: vide('NiveauService', ['findAll'], []) },
        { provide: EnseignantService, useValue: vide('EnseignantService', ['findAll'], { content: [] }) },
        { provide: FiliereService, useValue: vide('FiliereService', ['findAll'], []) },
        { provide: AnneeScolaireService, useValue: vide('AnneeScolaireService', ['findActive'], { id: 'a1' }) },
        { provide: ClasseService, useValue: jasmine.createSpyObj('ClasseService', ['findById']) },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'nouveau' }) } } },
      ],
    });
  }

  it('le référentiel de niveaux d’une école fondamentale va de la 1re à la 9e année, sans Licence', () => {
    configurer('FONDAMENTAL');
    const fixture = TestBed.createComponent(NiveauFormComponent);
    fixture.detectChanges();
    const options = Array.from(fixture.nativeElement.querySelectorAll('#referentiel option')) as HTMLOptionElement[];
    const libelles = options.map((o) => o.textContent?.trim());
    expect(libelles).toContain('9e année');
    expect(libelles).toContain('1re année');
    expect(libelles).not.toContain('Licence 1');
    expect(texteVisible(fixture.nativeElement)).not.toMatch(VOCABULAIRE_UNIVERSITAIRE);
  });

  it('choisir « 9e année » remplit le libellé, l’ordre et le cycle', () => {
    configurer('FONDAMENTAL');
    const fixture = TestBed.createComponent(NiveauFormComponent);
    fixture.detectChanges();
    fixture.componentInstance.choisirReferentiel('FONDAMENTAL_2|9e année');
    expect(fixture.componentInstance.form.value).toEqual(jasmine.objectContaining({ libelle: '9e année', ordre: 9, cycle: 'FONDAMENTAL_2' }));
  });

  it('un lycée se voit proposer 10e, 11e et Terminale', () => {
    configurer('SECONDAIRE');
    const fixture = TestBed.createComponent(NiveauFormComponent);
    fixture.detectChanges();
    const libelles = (Array.from(fixture.nativeElement.querySelectorAll('#referentiel option')) as HTMLOptionElement[])
      .map((o) => o.textContent?.trim());
    expect(libelles).toEqual(['Saisie libre', '10e année', '11e année', 'Terminale']);
  });

  for (const profil of ['FONDAMENTAL', 'SECONDAIRE', 'FONDAMENTAL_SECONDAIRE'] as ProfilEtablissement[]) {
    it(`aucun vocabulaire universitaire dans les formulaires d’un établissement ${profil}`, () => {
      configurer(profil);
      const classe = TestBed.createComponent(ClasseFormComponent);
      classe.detectChanges();
      expect(texteVisible(classe.nativeElement)).not.toMatch(VOCABULAIRE_UNIVERSITAIRE);

      const chiffres = TestBed.createComponent(ChiffreCleTabComponent);
      chiffres.detectChanges();
      chiffres.componentInstance.nouveau();
      chiffres.detectChanges();
      expect(texteVisible(chiffres.nativeElement)).not.toMatch(VOCABULAIRE_UNIVERSITAIRE);

      for (const type of ['formations', 'atouts'] as const) {
        const liste = TestBed.createComponent(TexteListeTabComponent);
        liste.componentInstance.type = type;
        liste.detectChanges();
        expect(Object.values(liste.componentInstance.libelles).join(' ')).not.toMatch(VOCABULAIRE_UNIVERSITAIRE);
      }
    });
  }

  it('une université garde ses exemples universitaires', () => {
    configurer('UNIVERSITE');
    const classe = TestBed.createComponent(ClasseFormComponent);
    classe.detectChanges();
    const nom = classe.nativeElement.querySelector('input[formControlName="nom"]') as HTMLInputElement;
    expect(nom.getAttribute('placeholder')).toBe('Ex. L1-A');
    const liste = TestBed.createComponent(TexteListeTabComponent);
    liste.componentInstance.type = 'formations';
    liste.detectChanges();
    expect(liste.componentInstance.libelles.placeholderTitre).toBe('Ex. Licence');
  });
});
