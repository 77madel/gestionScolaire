import { Role } from '../../core/models/api/enums';
import { menuUniversite } from '../menu-universite';
import { DepotDto, DevoirDto, cibleDe, depuisCible, etatDevoir, poids } from './cours.model';
import { formulaire } from './cours.service';

describe('Supports de cours', () => {
  it('affiche le poids avant le téléchargement', () => {
    expect(poids(300)).toBe('1 Ko');
    expect(poids(340_400)).toBe('340 Ko');
    expect(poids(2_449_000)).toBe('2,4 Mo');
  });

  it("dit à l'étudiant où en est son devoir", () => {
    const devoir = { limite: '2999-01-01T18:00:00', mien: null, refus: null } as DevoirDto;
    const depot = { enRetard: false, retour: null } as DepotDto;
    expect(etatDevoir(devoir).libelle).toBe('À remettre');
    expect(etatDevoir({ ...devoir, limite: '2020-01-01T18:00:00' }).libelle).toBe('En retard, encore accepté');
    expect(etatDevoir({ ...devoir, refus: 'La date limite est passée.' }).libelle).toBe('Non remis');
    expect(etatDevoir({ ...devoir, mien: depot, refus: 'La date limite est passée.' }).libelle).toBe('Remis');
    expect(etatDevoir({ ...devoir, mien: { ...depot, enRetard: true } }).libelle).toBe('Remis en retard');
    expect(etatDevoir({ ...devoir, mien: { ...depot, retour: 'Bon travail.' } }).libelle).toBe('Corrigé');
  });

  it('garde le destinataire choisi', () => {
    for (const cible of [{ groupeId: null, seanceId: null }, { groupeId: 'a', seanceId: null }, { groupeId: null, seanceId: 'b' }]) {
      expect(depuisCible(cibleDe(cible))).toEqual(cible);
    }
  });

  it("n'envoie que les champs remplis", () => {
    const corps = formulaire({ titre: 'Chapitre 1', lien: '', groupeId: null, retardAccepte: false }, null);
    expect(corps.get('titre')).toBe('Chapitre 1');
    expect(corps.get('retardAccepte')).toBe('false');
    expect(corps.has('lien') || corps.has('groupeId') || corps.has('fichier')).toBeFalse();
  });

  it('ne montre pas le contenu des cours à la scolarité', () => {
    const chemins = (role: Role) => menuUniversite(role).map((m) => m.path);
    expect(chemins(Role.RESPONSABLE_PEDAGOGIQUE)).toContain('/universite/cours');
    expect(chemins(Role.SECRETARIAT)).not.toContain('/universite/cours');
  });
});
