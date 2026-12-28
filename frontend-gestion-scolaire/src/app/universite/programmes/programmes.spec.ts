import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { ScolariteService } from '../scolarite.service';
import { EquivalencesComponent } from './equivalences.component';
import { EquivalencesDto, SyllabusDto, creditsChoisis, parSemestre } from './programmes.model';
import { ProgrammesService } from './programmes.service';
import { SyllabusComponent } from './syllabus.component';

const possibles = [
  { ueId: 'c', code: 'INF201', intitule: 'Langage C', semestre: 2, credits: 6 },
  { ueId: 'a', code: 'INF101', intitule: 'Algorithmique', semestre: 1, credits: 6 },
  { ueId: 'b', code: 'INF102', intitule: 'Analyse', semestre: 1, credits: 4 },
];

describe('programmes et équivalences', () => {
  it('range les UE par semestre et additionne les crédits cochés', () => {
    const choix = parSemestre(possibles);
    expect(choix.map((s) => s.ues.map((l) => l.ue.code))).toEqual([['INF101', 'INF102'], ['INF201']]);
    expect(creditsChoisis(choix)).toBe(0);
    choix[0].ues.forEach((l) => (l.choisie = true));
    expect(creditsChoisis(choix)).toBe(10);
  });

  function equivalences(peut: boolean) {
    const donnees: EquivalencesDto = { decision: null, creditsAnnonces: null, credits: 0, equivalences: [], possibles };
    const service = jasmine.createSpyObj<ProgrammesService>('ProgrammesService', ['equivalences', 'reconnaitre']);
    service.equivalences.and.returnValue(of(donnees));
    service.reconnaitre.and.returnValue(of(donnees));
    TestBed.configureTestingModule({
      imports: [EquivalencesComponent],
      providers: [...providersDeTest, { provide: ProgrammesService, useValue: service }, { provide: ScolariteService, useValue: { peut: () => peut } }],
    });
    const fixture = TestBed.createComponent(EquivalencesComponent);
    fixture.componentRef.setInput('inscriptionId', 'i1');
    fixture.detectChanges();
    return { fixture, service, donnees };
  }

  it('sans le droit et sans équivalence, rien ne s’affiche', () => {
    expect(equivalences(false).fixture.nativeElement.textContent.trim()).toBe('');
  });

  it('n’envoie que les UE cochées, avec leur note facultative', () => {
    const { fixture, service, donnees } = equivalences(true);
    const page = fixture.componentInstance;
    const prevenu = jasmine.createSpy();
    page.modifiees.subscribe(prevenu);
    page.ouvrir(donnees);
    const [s1, s2] = page.saisie!.choix;
    page.basculer(s1);
    s1.ues[0].moyenne = 13;
    s2.ues[0].moyenne = 9;
    page.enregistrer();
    expect(service.reconnaitre.calls.mostRecent().args[0].ues).toEqual([{ ueId: 'a', moyenne: 13 }, { ueId: 'b', moyenne: null }]);
    expect(prevenu).toHaveBeenCalled();
    expect(page.saisie).toBeNull();
  });

  it('un programme non écrit se dit, et ne s’écrit qu’avec le droit', () => {
    const texte = (modifiable: boolean) => {
      TestBed.resetTestingModule();
      TestBed.configureTestingModule({
        imports: [SyllabusComponent],
        providers: [...providersDeTest, { provide: ProgrammesService, useValue: { programme: () => of({ ecId: 'e1', modifieLe: null, modifiable } as SyllabusDto) } }],
      });
      const fixture = TestBed.createComponent(SyllabusComponent);
      fixture.componentRef.setInput('ecId', 'e1');
      fixture.detectChanges();
      return fixture.nativeElement.textContent as string;
    };
    expect(texte(false)).toContain("n'est pas encore écrit");
    expect(texte(false)).not.toContain('Écrire le programme');
    expect(texte(true)).toContain('Écrire le programme');
  });
});
