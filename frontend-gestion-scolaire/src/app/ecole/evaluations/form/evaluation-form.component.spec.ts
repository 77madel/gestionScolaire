import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import {
  AffectationEnseignantService,
  AnneeScolaireService,
  AuthService,
  ClasseService,
  EnseignantService,
  EvaluationService,
  MatiereService,
  NiveauService,
  ParametrageEvaluationService,
  PeriodeService,
} from '@core';
import { providersDeTest } from '../../../../testing/providers-de-test';
import { EvaluationFormComponent } from './evaluation-form.component';

/** Étape 4 : le barème d'une évaluation suit le cycle de la classe. */
describe('@etape-4 EvaluationFormComponent - barème par cycle', () => {
  function creer() {
    const espion = (nom: string, valeurs: Record<string, unknown>) => {
      const s = jasmine.createSpyObj(nom, Object.keys(valeurs));
      Object.entries(valeurs).forEach(([m, v]) => s[m].and.returnValue(of(v)));
      return s;
    };
    TestBed.configureTestingModule({
      imports: [EvaluationFormComponent],
      providers: [
        ...providersDeTest,
        { provide: AuthService, useValue: { sessionValue: { role: 'ADMIN', userId: 'u1' } } },
        { provide: AnneeScolaireService, useValue: espion('AnneeScolaireService', { findActive: { id: 'a1' } }) },
        { provide: PeriodeService, useValue: espion('PeriodeService', { findByAnneeScolaire: [] }) },
        { provide: MatiereService, useValue: espion('MatiereService', { findAll: [] }) },
        { provide: EnseignantService, useValue: espion('EnseignantService', { findAll: { content: [] } }) },
        {
          provide: ClasseService,
          useValue: espion('ClasseService', {
            findByAnneeScolaire: { content: [{ id: 'c3', nom: '3e A', niveauId: 'n3' }, { id: 'c10', nom: '10e A', niveauId: 'n10' }] },
          }),
        },
        {
          provide: NiveauService,
          useValue: espion('NiveauService', {
            findAll: [
              { id: 'n3', libelle: '3e année', ordre: 3, cycle: 'FONDAMENTAL_1' },
              { id: 'n10', libelle: '10e année', ordre: 10, cycle: 'SECONDAIRE' },
            ],
          }),
        },
        { provide: AffectationEnseignantService, useValue: jasmine.createSpyObj('AffectationEnseignantService', ['findByEnseignant']) },
        { provide: EvaluationService, useValue: jasmine.createSpyObj('EvaluationService', ['create']) },
        { provide: ParametrageEvaluationService, useValue: jasmine.createSpyObj('ParametrageEvaluationService', ['findByNiveauEtMatiere']) },
      ],
    });
    const fixture = TestBed.createComponent(EvaluationFormComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  function choisirClasse(composant: EvaluationFormComponent, classeId: string) {
    composant.form.patchValue({ classeId });
    composant.changerClasse();
  }

  it('15 est refusé en 3e année (sur 10) et le barème par défaut passe à 10', () => {
    const composant = creer();
    choisirClasse(composant, 'c3');
    expect(composant.baremeMax).toBe(10);
    expect(composant.form.value.bareme).toBe(10);
    composant.form.patchValue({ bareme: 15 });
    expect(composant.form.get('bareme')?.hasError('max')).toBeTrue();
  });

  it('15 est accepté en 10e année (sur 20)', () => {
    const composant = creer();
    choisirClasse(composant, 'c10');
    expect(composant.baremeMax).toBe(20);
    composant.form.patchValue({ bareme: 15 });
    expect(composant.form.get('bareme')?.valid).toBeTrue();
  });
});
