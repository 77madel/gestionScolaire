import { duree } from './donnees-ecole.model';

describe('Durée de conservation', () => {
  it('se lit en mois ou en années entières', () => {
    expect([6, 12, 18, 24].map(duree)).toEqual(['6 mois', '1 an', '18 mois', '2 ans']);
  });
});
