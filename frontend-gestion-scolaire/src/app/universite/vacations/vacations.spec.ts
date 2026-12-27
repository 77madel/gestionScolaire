import { Role } from '../../core/models/api/enums';
import { menuUniversite } from '../menu-universite';
import { ContratDto, dureeSeance, etatContrat, manque } from './vacations.model';

describe('Enseignants et vacations', () => {
  it('compte la durée d’une séance en heures', () => {
    expect(dureeSeance({ debut: '2026-12-01T08:00:00', fin: '2026-12-01T09:30:00' })).toBe(1.5);
  });

  it('dit où en est un contrat', () => {
    const contrat = { enCours: false, finProche: false, arreteLe: null, debut: '2020-01-01' } as ContratDto;
    expect(etatContrat({ ...contrat, enCours: true }).libelle).toBe('En cours');
    expect(etatContrat({ ...contrat, enCours: true, finProche: true }).libelle).toBe('Finit bientôt');
    expect(etatContrat({ ...contrat, arreteLe: '2020-02-01' }).libelle).toBe('Arrêté');
    expect(etatContrat({ ...contrat, debut: '2999-01-01' }).libelle).toBe('À venir');
    expect(etatContrat(contrat).libelle).toBe('Terminé');
  });

  it('nomme les pièces qui manquent', () => {
    expect(manque(['DIPLOME', 'CV'])).toBe('diplôme, CV');
  });

  it('ne montre pas les paiements au responsable pédagogique', () => {
    const chemins = (role: Role) => menuUniversite(role).map((m) => m.path);
    expect(chemins(Role.RESPONSABLE_PEDAGOGIQUE)).toContain('/universite/heures');
    expect(chemins(Role.RESPONSABLE_PEDAGOGIQUE)).not.toContain('/universite/etats-vacation');
    expect(chemins(Role.SECRETARIAT)).toContain('/universite/etats-vacation');
  });
});
