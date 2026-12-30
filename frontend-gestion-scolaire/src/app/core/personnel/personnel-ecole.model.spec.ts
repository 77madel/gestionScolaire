import { derniersMois, enHeures } from './personnel-ecole.model';

describe('@etape-0 Heures du personnel', () => {
  it('remonte douze mois en passant par la fin de l’année, même un 31', () => {
    const mois = derniersMois('2027-01-31').map((m) => m.valeur);
    expect(mois.length).toBe(12);
    expect(mois.slice(0, 3)).toEqual(['2027-01', '2026-12', '2026-11']);
    expect(mois[11]).toBe('2026-02');
  });

  it('écrit les heures avec une virgule', () => {
    expect(enHeures(2)).toBe('2 h');
    expect(enHeures(1.5)).toBe('1,5 h');
  });
});
