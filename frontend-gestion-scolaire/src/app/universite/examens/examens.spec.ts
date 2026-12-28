import { proposerSalles } from './examens.model';

describe('Examens université', () => {
  const salles = [
    { id: 'petite', nom: 'S1', capacite: 30 },
    { id: 'grande', nom: 'Amphi', capacite: 100 },
    { id: 'moyenne', nom: 'S2', capacite: 50 },
  ];

  it('propose les plus grandes salles, juste ce qu’il faut', () => {
    expect(proposerSalles(salles, 80).map((s) => s.salleId)).toEqual(['grande']);
    expect(proposerSalles(salles, 120).map((s) => s.salleId)).toEqual(['grande', 'moyenne']);
    expect(proposerSalles(salles, 0)).toEqual([]);
  });

  it('propose toutes les salles s’il manque des places', () => {
    expect(proposerSalles(salles, 500).length).toBe(3);
  });
});
