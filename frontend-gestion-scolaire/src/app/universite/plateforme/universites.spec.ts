import { FicheUniversiteDto, alertes, filtrer } from './universites.component';

describe('Universités de la plateforme', () => {
  const maintenant = new Date('2026-12-29T12:00:00');
  const active = { id: '1', nom: 'Université de Ségou', active: true, annees: '2026-2027', derniereConnexion: new Date().toISOString() } as FicheUniversiteDto;
  const neuve = { ...active, id: '2', nom: 'Institut Kayes', annees: null, derniereConnexion: null };
  const fermee = { ...neuve, id: '3', nom: 'Ancienne', active: false };
  const noms = (liste: FicheUniversiteDto[]) => liste.map((u) => u.id);

  it('signale une université active qui ne se sert pas de l’application', () => {
    expect(alertes({ ...active, derniereConnexion: '2026-12-01T08:00:00' }, maintenant)).toEqual([]);
    expect(alertes({ ...active, derniereConnexion: '2026-11-19T08:00:00' }, maintenant)).toEqual(['Sans connexion depuis 40 jours']);
    expect(alertes(neuve, maintenant)).toEqual(['Aucune année ouverte', 'Jamais connectée']);
    expect(alertes(fermee, maintenant)).toEqual([]);
  });

  it('filtre par situation et par nom, sans tenir compte des accents', () => {
    const toutes = [active, neuve, fermee];
    expect(noms(filtrer(toutes, 'TOUTES', ''))).toEqual(['1', '2', '3']);
    expect(noms(filtrer(toutes, 'SURVEILLER', ''))).toEqual(['2']);
    expect(noms(filtrer(toutes, 'DESACTIVEES', ''))).toEqual(['3']);
    expect(noms(filtrer(toutes, 'TOUTES', ' segou'))).toEqual(['1']);
  });
});
