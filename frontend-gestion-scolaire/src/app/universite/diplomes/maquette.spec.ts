import { FondDto } from './diplomes.model';
import { aimanter, changerFond, contenir, nouvelleZone, remplirExemple, zonesDeDepart } from './maquette.model';

describe('Maquette de diplôme importée', () => {
  const a4: FondDto = { id: 'a', nom: 'diplome.pdf', largeur: 297, hauteur: 210 };

  it('montre un exemple à la place des mots', () => {
    expect(remplirExemple('{prenom} {nom} {inconnu}')).toBe('Awa Diallo {inconnu}');
  });

  it('propose des textes qui tiennent sur la feuille, avec un seul QR code', () => {
    for (const fond of [a4, { ...a4, largeur: 210, hauteur: 297 }]) {
      const zones = zonesDeDepart('DIPLOME', fond);
      expect(zones.filter((z) => z.qr).length).toBe(1);
      expect(zones.map((z) => contenir(z, fond))).toEqual(zones);
      const textes = zones.map((z) => z.texte).join();
      for (const mot of ['{nom}', '{diplome}', '{numero}']) expect(textes).toContain(mot);
    }
  });

  it('ramène une zone dans la feuille', () => {
    expect(contenir(nouvelleZone('A', 290, -4, 50), a4)).toEqual(jasmine.objectContaining({ x: 247, y: 0, largeur: 50 }));
    expect(contenir({ ...nouvelleZone('', 0, 200, 25), qr: true }, a4).y).toBe(185);
  });

  it('garde les places quand le dessin change de taille', () => {
    const maquette = { fondId: 'a', imprimerFond: true, fond: a4, zones: [nouvelleZone('A', 29.7, 21, 100)] };
    const suite = changerFond(maquette, { id: 'b', nom: 'b', largeur: 594, hauteur: 420 });
    expect(suite.fondId).toBe('b');
    expect(suite.zones[0]).toEqual(jasmine.objectContaining({ x: 59.4, y: 42, largeur: 200 }));
  });

  it('colle au milieu', () => {
    expect(aimanter(99, 100, 297)).toBe(98.5);
    expect(aimanter(90, 100, 297)).toBe(90);
  });
});
