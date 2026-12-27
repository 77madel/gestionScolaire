import { Role } from '../../core/models/api/enums';
import { menuUniversite } from '../menu-universite';
import { ChiffreDto, TableauDto, evolution, formater, longueurs, teinte } from './statistiques.model';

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

  it('mesure les barres sur la plus grande valeur, ou sur 100 pour un taux', () => {
    const tableau = {
      colonnes: [{ titre: 'Formation', format: 'TEXTE' }, { titre: 'Étudiants', format: 'NOMBRE' }],
      lignes: [{ valeurs: ['A', 40], lien: null }, { valeurs: ['B', 10], lien: null }, { valeurs: ['C', null], lien: null }],
      graphique: 1,
    } as TableauDto;
    expect(longueurs(tableau)).toEqual([100, 25, 0]);
    expect(longueurs({ ...tableau, colonnes: [tableau.colonnes[0], { titre: 'Taux', format: 'TAUX' }] })).toEqual([40, 10, 0]);
    expect(longueurs({ ...tableau, graphique: null })).toEqual([]);
  });

  it('fonce la couleur avec l’occupation', () => {
    expect(teinte(0).fond).toBe('transparent');
    expect(teinte(null).fond).toBe('transparent');
    expect(teinte(10).fond).not.toBe(teinte(60).fond);
    expect(teinte(100).texte).toBe('#ffffff');
  });

  it('est dans le menu de tout le personnel de scolarité', () => {
    for (const role of [Role.ADMINISTRATEUR, Role.SECRETARIAT, Role.RESPONSABLE_PEDAGOGIQUE]) {
      expect(menuUniversite(role).map((m) => m.path)).toContain('/universite/statistiques');
    }
  });
});
