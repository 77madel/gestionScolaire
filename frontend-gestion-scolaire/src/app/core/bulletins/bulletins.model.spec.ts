import { appreciationProposee } from './bulletins.model';

describe('appreciationProposee', () => {
  it('suit la moyenne, sur 20 comme sur 10', () => {
    expect(appreciationProposee(16, 20)).toBe('Excellent travail, continuez ainsi.');
    expect(appreciationProposee(8, 10)).toBe('Excellent travail, continuez ainsi.');
    expect(appreciationProposee(9.99, 20)).toBe('Résultats encore fragiles. Revoyez les leçons chaque jour.');
    expect(appreciationProposee(0, 20)).toContain('soutien');
  });

  it("a d'autres phrases pour le conseil de classe", () => {
    expect(appreciationProposee(12, 20, true)).toBe('Bons résultats. Vous pouvez encore progresser.');
  });
});
