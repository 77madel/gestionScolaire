import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { FormulaireSeanceComponent } from './formulaire-seance.component';
import { GrilleSemaineComponent } from './grille-semaine.component';
import { SeanceDto, SemestrePlanningDto, VerificationDto } from './planning.model';
import { PlanningService } from './planning.service';
import { blocages, datesRepetees, lundiDe, placer } from './semaine';

function seance(id: string, debut: string, fin: string, valeurs: Partial<SeanceDto> = {}): SeanceDto {
  return {
    id, serieId: null, ecId: 'ec1', ecCode: 'INF101', ecIntitule: 'Algorithmique', type: 'TD', enseignantId: 'e1', enseignant: 'Oumar Keita',
    salleId: 's1', salle: 'A1', groupes: [{ id: 'g1', type: 'TD', code: 'TD1', formationId: 'f1', semestre: 1 }],
    debut: `2027-01-04T${debut}:00`, fin: `2027-01-04T${fin}:00`, statut: 'PLANIFIEE', publiee: true, remplacement: null, motif: null,
    rattrape: null, rattrapeeLe: null, alertes: [], ...valeurs,
  };
}

const DONNEES: SemestrePlanningDto = {
  periode: { debut: '2027-01-04', fin: '2027-03-31' },
  ecs: [{ id: 'ec1', code: 'INF101', intitule: 'Algorithmique', ue: 'UE1', promotion: '2026', heuresCm: 20, heuresTd: 10, heuresTp: 0 }],
  groupes: [
    { id: 'g0', anneeId: 'a1', formationId: 'f1', semestre: 1, type: 'CM', code: 'CM1', capacite: 100, effectif: 0 },
    { id: 'g1', anneeId: 'a1', formationId: 'f1', semestre: 1, type: 'TD', code: 'TD1', capacite: 30, effectif: 0 },
  ],
  enseignants: [{ id: 'e1', nom: 'Oumar Keita', matricule: 'E1' }, { id: 'e2', nom: 'Mariam Diarra', matricule: 'E2' }],
  salles: [{ id: 's1', nom: 'A1', capacite: 40 }],
  affectations: [{ id: 'x1', enseignantId: 'e1', enseignant: 'Oumar Keita', ecId: 'ec1', groupeId: 'g0' }],
  volumes: [],
};

describe('Emploi du temps université', () => {
  it('répète le même jour jusqu’à la dernière date, sans la dépasser', () => {
    expect(datesRepetees('2027-01-04', '2027-01-24')).toEqual(['2027-01-04', '2027-01-11', '2027-01-18']);
    expect(lundiDe('2027-01-03')).toBe('2026-12-28');
    expect(lundiDe('2027-01-04')).toBe('2027-01-04');
  });

  it('range côte à côte les séances simultanées seulement', () => {
    const [a, b, c] = placer([seance('a', '08:00', '10:00'), seance('b', '09:00', '11:00'), seance('c', '11:00', '12:00')]);
    expect([a.colonne, a.colonnes, b.colonne, b.colonnes]).toEqual([0, 2, 1, 2]);
    expect([c.colonne, c.colonnes]).toEqual([0, 1]);
  });

  it('grise un enseignant chaque mardi de la période', () => {
    const mardi = { enseignantId: 'e1', debut: '2027-01-01', fin: '2027-01-08', jour: 2, heureDebut: '08:00:00', heureFin: '12:00:00', motif: null };
    expect(blocages([mardi], '2027-01-04').map((b) => b.date)).toEqual(['2027-01-05']);
    expect(blocages([mardi], '2027-01-11')).toEqual([]);
  });

  it('un jour férié ne se remplit pas d’un clic', () => {
    TestBed.configureTestingModule({ imports: [GrilleSemaineComponent] });
    const fixture = TestBed.createComponent(GrilleSemaineComponent);
    fixture.componentRef.setInput('lundi', '2027-01-04');
    fixture.componentRef.setInput('modifiable', true);
    fixture.componentRef.setInput('seances', [seance('a', '08:00', '10:00')]);
    fixture.componentRef.setInput('joursFeries', [{ libelle: 'Fête', debut: '2027-01-05', fin: '2027-01-05' }]);
    const placements: unknown[] = [];
    fixture.componentInstance.placer.subscribe((p) => placements.push(p));
    fixture.detectChanges();
    const corps = (fixture.nativeElement as HTMLElement).querySelectorAll<HTMLElement>('.grille__corps');
    expect(corps.length).toBe(6);
    corps[1].click();
    expect(placements).toEqual([]);
    corps[2].click();
    expect(placements.length).toBe(1);
  });

  describe('formulaire', () => {
    function formulaire(verification: VerificationDto) {
      const service = jasmine.createSpyObj<PlanningService>('PlanningService', ['verifier', 'creer', 'modifier']);
      service.verifier.and.returnValue(of(verification));
      service.creer.and.returnValue(of([]));
      TestBed.configureTestingModule({ imports: [FormulaireSeanceComponent], providers: [...providersDeTest, { provide: PlanningService, useValue: service }] });
      const fixture = TestBed.createComponent(FormulaireSeanceComponent);
      fixture.componentRef.setInput('anneeId', 'a1');
      fixture.componentRef.setInput('donnees', DONNEES);
      fixture.componentRef.setInput('depart', { date: '2027-01-04', heure: '08:00' });
      fixture.detectChanges();
      const c = fixture.componentInstance;
      c.ecId = 'ec1';
      c.changerEc();
      c.salleId = 's1';
      return { c, service };
    }

    it('propose l’enseignant affecté et exige un motif pour un remplaçant', () => {
      const { c } = formulaire({ occurrences: [], avertissements: [] });
      expect(c.types).toEqual(['CM', 'TD']);
      expect([c.enseignantId, c.valide]).toEqual(['e1', true]);
      c.enseignantId = 'e2';
      expect(c.valide).toBeFalse();
      c.remplacement = 'Malade';
      expect(c.valide).toBeTrue();
    });

    it('n’enregistre rien sans accord quand une date pose problème', () => {
      const { c, service } = formulaire({ occurrences: [{ date: '2027-01-04', probleme: null }, { date: '2027-01-11', probleme: 'Jour sans cours : Fête.' }], avertissements: [] });
      c.repeter = true;
      c.jusquAu = '2027-01-11';
      c.soumettre();
      expect(service.creer).not.toHaveBeenCalled();
      c.enregistrer(c.possibles, true);
      expect(service.creer.calls.mostRecent().args[0].dates).toEqual(['2027-01-04']);
    });

    it('enregistre aussitôt quand rien n’est à signaler', () => {
      const { c, service } = formulaire({ occurrences: [{ date: '2027-01-04', probleme: null }], avertissements: [] });
      c.soumettre();
      expect(service.creer).toHaveBeenCalledTimes(1);
    });
  });
});
