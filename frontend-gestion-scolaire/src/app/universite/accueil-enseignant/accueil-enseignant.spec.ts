import { AccueilEnseignantDto, CoursAccueilDto, SeanceAccueilDto, heures, taches } from './accueil-enseignant.model';

describe("Tableau de bord de l'enseignant d'université", () => {
  const cours = { anneeId: 'a', ecId: 'e', intitule: 'Algorithmique', seances: 4, remplies: 4, notesSaisies: 10, notesAttendues: 10, notesEnRetard: false, aCorriger: 0 } as CoursAccueilDto;
  const accueil = { prochaines: [], cours: [cours] } as unknown as AccueilEnseignantDto;

  it('écrit les heures', () => {
    expect(heures(120)).toBe('2 h');
    expect(heures(90)).toBe('1 h 30');
    expect(heures(0)).toBe('0 h');
  });

  it('ne demande rien quand tout est à jour', () => {
    expect(taches(accueil)).toEqual([]);
  });

  it('met ce qui presse en premier', () => {
    const seance = { seance: { id: 's', ecIntitule: 'Algorithmique' }, appel: false } as SeanceAccueilDto;
    const liste = taches({ ...accueil, prochaines: [seance], cours: [{ ...cours, remplies: 3, aCorriger: 2 }, { ...cours, notesSaisies: 9, notesEnRetard: true }] });
    expect(liste.map((t) => t.urgente)).toEqual([true, true, false, false]);
    expect(liste[0].lien).toEqual(['/ecole/appel', 's']);
    expect(liste[1].texte).toContain('1 note à saisir');
    expect(liste[2].texte).toContain('2 travaux à corriger');
    expect(liste[3].texte).toContain('1 séance à noter');
  });
});
