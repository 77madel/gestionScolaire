import { JourSemaine } from '../models/api/enums';
import { CoursDto, EnMain, GrilleDto, decouperPlages, empechement, jourDe, seancesDe } from './edt.model';

const LUNDI = JourSemaine.LUNDI;
const plage = (debut: string, fin: string, jour = LUNDI) => ({ jour, debut, fin });
const cours = (id: string, classeId: string, enseignantId: string, debut: string, fin: string, codeRegroupement: string | null = null): CoursDto => ({
  id, classeId, classe: classeId, matiereId: 'm', matiere: 'Maths', enseignantId, enseignant: enseignantId, salleId: 's', salle: 'S1', jour: LUNDI, debut, fin, codeRegroupement,
});

describe('Emploi du temps des écoles', () => {
  it('coupe une plage en cours et laisse le reste trop court', () => {
    expect(decouperPlages([plage('08:00:00', '10:30:00')], 60)).toEqual([plage('08:00', '09:00'), plage('09:00', '10:00')]);
    expect(decouperPlages([plage('08:00', '12:00')], 0)).toEqual([]);
  });

  it("prend les horaires du cycle, sinon ceux de l'école, et la demi-journée de la classe", () => {
    const ecole: GrilleDto = { id: null, cycle: null, vacation: 'JOURNEE', dureeMinutes: 120, plages: [plage('08:00', '12:00'), plage('15:00', '17:00')] };
    const premier: GrilleDto = { ...ecole, cycle: 'FONDAMENTAL_1', plages: [plage('07:30', '09:30')] };
    expect(seancesDe([ecole, premier], 'FONDAMENTAL_1', 'JOURNEE').map((s) => s.debut)).toEqual(['07:30']);
    expect(seancesDe([ecole, premier], 'FONDAMENTAL_2', 'JOURNEE').length).toBe(3);
    expect(seancesDe([ecole, premier], 'FONDAMENTAL_2', 'APRES_MIDI').map((s) => s.debut)).toEqual(['15:00']);
  });

  it('dit pourquoi une case est refusée, sans compter le cours déplacé ni ses classes réunies', () => {
    const e: EnMain = { classeIds: ['7A'], matiereId: 'm', matiere: 'Maths', enseignantId: 'Diarra', enseignant: 'Diarra' };
    expect(empechement(e, plage('08:00', '09:00'), [cours('1', '7A', 'Sow', '08:00:00', '09:00:00')], [])).toContain('7A a déjà');
    expect(empechement(e, plage('08:00', '09:00'), [cours('1', '7B', 'Diarra', '08:30:00', '09:30:00')], [])).toBe('Diarra est en 7B');
    expect(empechement(e, plage('09:00', '10:00'), [cours('1', '7B', 'Diarra', '08:00:00', '09:00:00')], [])).toBe('');
    const reunis = [cours('1', '7A', 'Diarra', '08:00', '09:00', 'g'), cours('2', '7B', 'Diarra', '08:00', '09:00', 'g')];
    expect(empechement({ ...e, classeIds: ['7A', '7B'], coursId: '1' }, plage('08:00', '09:00'), reunis, [])).toBe('');
  });

  it('respecte les heures où un enseignant peut venir', () => {
    const e: EnMain = { classeIds: ['7A'], matiereId: 'm', matiere: 'Maths', enseignantId: 'Diarra', enseignant: 'Diarra' };
    const matin = [{ ...plage('08:00:00', '10:00:00'), disponible: true }];
    expect(empechement(e, plage('08:00', '09:00'), [], matin)).toBe('');
    expect(empechement(e, plage('10:00', '11:00'), [], matin)).toContain("n'est pas disponible");
    expect(empechement(e, plage('08:00', '09:00'), [], [{ ...matin[0], disponible: false }])).toContain("n'est pas disponible");
  });

  it('ne trouve pas de jour de cours le dimanche', () => {
    expect(jourDe('2026-12-28')).toBe(LUNDI);
    expect(jourDe('2026-12-27')).toBeUndefined();
  });
});
