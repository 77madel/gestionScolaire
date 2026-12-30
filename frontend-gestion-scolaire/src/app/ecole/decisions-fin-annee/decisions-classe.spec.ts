import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import { AnneeScolaireService, AuthService, DecisionLigneDto, FiliereService, PassageEcoleService, Role, StatutDecision, TypeDecision } from '@core';
import { providersDeTest } from '../../../testing/providers-de-test';
import { DecisionsClasseComponent } from './decisions-classe.component';

const ligne = (id: string, plus: Partial<DecisionLigneDto> = {}): DecisionLigneDto => ({
  id, eleveId: id, matricule: id, eleve: id, classeId: 'c', classe: '7e A', bareme: 20, moyenneAnnuelle: 12, moyennes: [12], heuresAbsence: 4.5, retards: 1, conduite: 15, incidents: 0, redoublements: 0, alerteRedoublements: false,
  examen: null, resultatExamen: null, proposition: 'PASSAGE', type: TypeDecision.PASSAGE, motifSortie: null, niveauId: null, niveau: null, filiereId: null, filiere: null, motif: null, familleEntendueLe: null,
  statut: StatutDecision.EN_ATTENTE, valideeLe: null, valideePar: null, voeux: [], ...plus,
});

describe('Conseil de fin d’année', () => {
  function ouvrir(role: Role, ...lignes: DecisionLigneDto[]): DecisionsClasseComponent {
    const service = jasmine.createSpyObj('PassageEcoleService', ['classes', 'classe']);
    service.classes.and.returnValue(of([{ classeId: 'c', classe: '7e A', eleves: 3, enAttente: 2, validees: 1, sansProposition: 0 }]));
    service.classe.and.returnValue(of(lignes));
    TestBed.configureTestingModule({
      providers: [
        ...providersDeTest,
        { provide: PassageEcoleService, useValue: service },
        { provide: AnneeScolaireService, useValue: { findActive: () => of({ id: 'a' }) } },
        { provide: FiliereService, useValue: { findAll: () => of([]) } },
        { provide: AuthService, useValue: { sessionValue: { role }, session$: of(null) } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ classeId: 'c' }) } } },
      ],
    });
    const fixture = TestBed.createComponent(DecisionsClasseComponent);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('un cas à examiner ou une décision validée ne part jamais en lot', () => {
    const c = ouvrir(Role.ADMINISTRATEUR, ligne('1'), ligne('2', { proposition: 'CAS_A_EXAMINER', type: TypeDecision.REDOUBLEMENT }), ligne('3', { statut: StatutDecision.VALIDEE }));
    c.cocherTout(true);
    expect([...c.coches]).toEqual(['1']);
    c.decider(c.lignes![1]);
    expect(c.c.type).toBe('');
    expect(c.assiduite(c.lignes![0])).toBe("4,5 h d'absence, 1 retard, conduite 15/20");
  });

  it('seule la direction peut exclure, et l’examen officiel limite le choix', () => {
    const ajourne = ligne('1', { examen: 'DEF', resultatExamen: 'AJOURNE', proposition: 'REDOUBLEMENT', type: TypeDecision.REDOUBLEMENT });
    const c = ouvrir(Role.RESPONSABLE_PEDAGOGIQUE, ajourne);
    expect(c.choix(ajourne)).toEqual([TypeDecision.REDOUBLEMENT, TypeDecision.SORTIE]);
    c.cocherTout(true);
    expect(c.nonAdmisCoches).toBeTrue();
    expect(c.choix(ligne('2'))).not.toContain(TypeDecision.EXCLUSION);
  });
});
