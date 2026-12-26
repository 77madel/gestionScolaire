import { MemoireDto, StageDto, erreurSoutenance, etatStage, soutenanceASaisir } from './stages.model';

describe('Stages et mémoires', () => {
  const stage = { annuleLe: null, signee: false, signeEtudiant: null, signeEntreprise: '2027-01-04', signeUniversite: null } as StageDto;
  const memoire = { directeurId: 'd1', soutenance: null } as MemoireDto;

  it('compte les signatures attendues', () => {
    expect(etatStage(stage).libelle).toBe('2 signatures attendues');
    expect(etatStage({ ...stage, signeEtudiant: '2027-01-04' }).libelle).toBe('1 signature attendue');
    expect(etatStage({ ...stage, signee: true }).libelle).toBe('Convention signée');
    expect(etatStage({ ...stage, signee: true, annuleLe: '2027-01-05T08:00:00' }).libelle).toBe('Annulé');
  });

  it('prépare un jury avec le directeur', () => {
    const s = soutenanceASaisir(memoire, 3);
    expect(s.jury.map((m) => m.fonction)).toEqual(['PRESIDENT', 'RAPPORTEUR', 'EXAMINATEUR']);
    expect(s.jury[1].enseignantId).toBe('d1');
    expect(soutenanceASaisir(memoire, 1).jury.length).toBe(1);
  });

  it('reprend la soutenance déjà fixée', () => {
    const s = soutenanceASaisir({ ...memoire, soutenance: { salleId: 's1', debut: '2027-01-04T08:30:00', fin: '2027-01-04T10:00:00',
      jury: [{ fonction: 'PRESIDENT', enseignantId: 'p1', nom: 'Oumar Keita' }, { fonction: 'EXAMINATEUR', enseignantId: null, nom: 'Mme Sy' }] } } as MemoireDto, 3);
    expect([s.jour, s.debut, s.fin]).toEqual(['2027-01-04', '08:30', '10:00']);
    expect(s.jury.map((m) => m.nom)).toEqual([null, 'Mme Sy']);
  });

  it('refuse un jury incomplet', () => {
    const s = { ...soutenanceASaisir(memoire, 2), salleId: 's1', jour: '2027-01-04', debut: '08:00', fin: '09:00' };
    expect(erreurSoutenance(s, 2)).toContain('pas choisi');
    s.jury[0].enseignantId = 'd1';
    expect(erreurSoutenance(s, 2)).toContain('deux fois');
    s.jury[0].enseignantId = 'p1';
    expect(erreurSoutenance(s, 2)).toBe('');
    expect(erreurSoutenance(s, 3)).toContain('au moins 3');
    expect(erreurSoutenance({ ...s, fin: '08:00' }, 2)).toContain('après son début');
    s.jury[0].fonction = 'EXAMINATEUR';
    expect(erreurSoutenance(s, 2)).toContain('président');
  });
});
