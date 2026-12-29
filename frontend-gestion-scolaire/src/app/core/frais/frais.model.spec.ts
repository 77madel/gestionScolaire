import { decouper, somme } from './frais.model';

describe('decouper', () => {
  const annee = { dateDebut: '2026-10-01', dateFin: '2027-06-30' };

  it('fait toujours exactement la somme, en parts rondes', () => {
    for (const total of [100000, 87500, 3, 45001]) {
      for (const rythme of ['UNE_FOIS', 'TRIMESTRIEL', 'MENSUEL'] as const) {
        const tranches = decouper(total, annee, rythme);
        if (tranches.length) expect(somme(tranches.map((t) => t.montant))).toBe(total);
      }
    }
    expect(decouper(100000, annee, 'TRIMESTRIEL').map((t) => t.montant)).toEqual([33000, 33000, 34000]);
  });

  it("reste dans l'année", () => {
    const mois = decouper(80000, annee, 'MENSUEL');
    expect(mois[0]).toEqual({ libelle: 'Novembre 2026', dateEcheance: '2026-11-05', montant: 10000 });
    expect(mois.length).toBe(8);
    expect(mois[7].dateEcheance).toBe('2027-06-05');
    expect(decouper(5000, { dateDebut: '2026-10-01', dateFin: '2026-10-20' }, 'UNE_FOIS')[0].dateEcheance).toBe('2026-10-20');
  });

  it('ne propose rien pour une somme trop petite', () => {
    expect(decouper(0, annee, 'MENSUEL')).toEqual([]);
  });
});
