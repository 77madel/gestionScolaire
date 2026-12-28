import { ExemplaireDto, OuvrageDto, PretDto, ReservationDto, disponibilite, etatExemplaire, etatPret, etatReservation, reservable, saisieDe } from './bibliotheque.model';

describe('Bibliothèque', () => {
  const ouvrage = { genre: 'LIVRE', exemplaires: 2, disponibles: 2, surPlace: false, diffusion: 'LIBRE', archive: false, telechargeable: false, lien: null, prochainRetour: null } as OuvrageDto;

  it('dit si un ouvrage est disponible', () => {
    expect(disponibilite(ouvrage).libelle).toBe('2 disponibles');
    expect(disponibilite({ ...ouvrage, disponibles: 1 }).libelle).toBe('Disponible');
    expect(disponibilite({ ...ouvrage, disponibles: 0, prochainRetour: '2027-01-09' }).libelle).toBe('Sorti, retour prévu le 09/01/2027');
    expect(disponibilite({ ...ouvrage, disponibles: 0 }).libelle).toBe('Sorti');
    expect(disponibilite({ ...ouvrage, surPlace: true }).libelle).toBe('Sur place');
    expect(disponibilite({ ...ouvrage, exemplaires: 0, disponibles: 0 }).libelle).toBe('Aucun exemplaire');
    expect(disponibilite({ ...ouvrage, exemplaires: 0, telechargeable: true }).libelle).toBe('En ligne');
  });

  it('ne propose de réserver que ce qui est sorti et se prête', () => {
    expect(reservable(ouvrage)).toBeFalse();
    expect(reservable({ ...ouvrage, disponibles: 0 })).toBeTrue();
    expect(reservable({ ...ouvrage, disponibles: 0, surPlace: true })).toBeFalse();
    expect(reservable({ ...ouvrage, exemplaires: 0, disponibles: 0 })).toBeFalse();
  });

  it('montre les retards et les pertes', () => {
    const pret = { echeance: '2027-01-09', joursDeRetard: 0, perduLe: null } as PretDto;
    expect(etatPret(pret).libelle).toBe('À rendre le 09/01/2027');
    expect(etatPret({ ...pret, joursDeRetard: 1 }).libelle).toBe('1 jour de retard');
    expect(etatPret({ ...pret, joursDeRetard: 4, perduLe: '2027-01-12T08:00:00' }).libelle).toBe('Perdu');
  });

  it("montre l'état d'un exemplaire et d'une réservation", () => {
    const exemplaire = { etat: 'EN_SERVICE', pret: null, miseDeCote: null } as ExemplaireDto;
    expect(etatExemplaire(exemplaire).libelle).toBe('Disponible');
    expect(etatExemplaire({ ...exemplaire, pret: {} as PretDto }).libelle).toBe('Prêté');
    expect(etatExemplaire({ ...exemplaire, etat: 'PERDU' }).libelle).toBe('Perdu');
    expect(etatReservation({ statut: 'EN_ATTENTE', rang: 1 } as ReservationDto).libelle).toBe("1er dans l'attente");
    expect(etatReservation({ statut: 'PRETE', jusquAu: '2027-01-09' } as ReservationDto).libelle).toContain('09/01/2027');
  });

  it("reprend la notice d'un ouvrage", () => {
    expect(saisieDe(null).genre).toBe('LIVRE');
    expect(saisieDe({ ...ouvrage, titre: 'Algorithmique', diffusion: 'SUR_PLACE' }).diffusion).toBe('SUR_PLACE');
  });
});
