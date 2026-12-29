import { ChiffreDto, TableauDto, barres, evolution, formater, forme, teinte } from './statistiques.model';

describe('Statistiques de l’université', () => {
  const espaces = (texte: string) => texte.replace(/\s/g, ' ');

  it('écrit chaque valeur avec son unité', () => {
    expect(espaces(formater(1250000, 'MONTANT'))).toBe('1 250 000 FCFA');
    expect(formater(66.7, 'TAUX')).toBe('66,7 %');
    expect(formater(3, 'ECART')).toBe('+3');
    expect(formater(-3, 'ECART')).toBe('-3');
    expect(formater(0, 'ECART')).toBe('0');
    expect(formater(null, 'NOMBRE')).toBe('-');
  });

  it('compare deux taux en points', () => {
    const chiffre = { format: 'TAUX', valeur: 66.7, precedent: 60 } as ChiffreDto;
    expect(evolution(chiffre)).toBe('+6,7 points');
    expect(evolution({ ...chiffre, format: 'NOMBRE', valeur: 58 })).toBe('-2');
    expect(evolution({ ...chiffre, valeur: 60 })).toBe('comme');
    expect(evolution({ ...chiffre, precedent: null })).toBe('');
  });

  const tableau = {
    colonnes: [{ titre: 'Formation', format: 'TEXTE' }, { titre: 'Étudiants', format: 'NOMBRE' }],
    lignes: [{ valeurs: ['A', 40], lien: null }, { valeurs: ['B', 10], lien: null }, { valeurs: ['C', null], lien: null }],
    graphique: 1,
  } as TableauDto;
  const longueurs = (t: TableauDto) => barres(t).map((b) => b.longueur);

  it('mesure les barres sur la plus grande valeur, ou sur 100 pour un taux', () => {
    expect(longueurs(tableau)).toEqual([100, 25, 0]);
    expect(longueurs({ ...tableau, colonnes: [tableau.colonnes[0], { titre: 'Taux', format: 'TAUX' }] })).toEqual([40, 10, 0]);
    expect(longueurs({ ...tableau, graphique: null })).toEqual([]);
  });

  it('met l’année précédente sur la même échelle', () => {
    const [a, b] = barres({
      ...tableau,
      colonnes: [...tableau.colonnes, { titre: 'Année précédente', format: 'NOMBRE' }],
      lignes: [{ valeurs: ['A', 40, 80], lien: null }, { valeurs: ['B', 10, null], lien: null }],
    });
    expect([a.longueur, a.longueurPrecedente, a.precedent, a.ecart]).toEqual([50, 100, '80', '-40']);
    expect([b.longueurPrecedente, b.precedent, b.ecart]).toEqual([0, null, '']);
  });

  it('explique un taux par les deux nombres qui le composent', () => {
    const [a] = barres({
      ...tableau,
      colonnes: [{ titre: 'Formation', format: 'TEXTE' }, { titre: 'Semestre', format: 'NOMBRE' }, { titre: 'Jugés', format: 'NOMBRE' }, { titre: 'Validés', format: 'NOMBRE' }, { titre: 'Réussite', format: 'TAUX' }],
      lignes: [{ valeurs: ['Licence', 2, 20, 15, 75], lien: null }],
      graphique: 4,
    });
    expect([a.libelle, a.detail, a.valeur, a.longueur]).toEqual(['Licence, semestre 2', 'Validés : 15 sur 20', '75 %', 75]);
  });

  it('choisit le graphique selon le contenu', () => {
    expect(forme(tableau)).toBe('BARRES');
    expect(forme({ ...tableau, graphique: null })).toBeNull();
    expect(forme({ ...tableau, chaleur: true })).toBe('CARTE');
    expect(forme({ ...tableau, colonnes: [{ titre: 'Mois', format: 'TEXTE' }, tableau.colonnes[1]] })).toBe('MOIS');
    const parts = { ...tableau, colonnes: [...tableau.colonnes, { titre: 'Part', format: 'TAUX' as const }] };
    expect(forme(parts)).toBe('BARRES');
    expect(forme({ ...parts, lignes: parts.lignes.slice(0, 2) })).toBe('PARTS');
  });

  it('fonce la couleur avec l’occupation', () => {
    expect(teinte(0).fond).toBe('transparent');
    expect(teinte(null).fond).toBe('transparent');
    expect(teinte(10).fond).not.toBe(teinte(60).fond);
    expect(teinte(100).texte).toBe('#ffffff');
  });
});
