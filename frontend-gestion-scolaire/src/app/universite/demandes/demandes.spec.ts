import { DemandeSaisie, TypeDemandeDto, erreurCircuit, estComplete, saisieVide, servicesAjoutables } from './demandes.model';

function type(plus: Partial<TypeDemandeDto> = {}): TypeDemandeDto {
  return { id: 't', intitule: 'Relevé', nature: 'SIMPLE', delaiJours: 5, circuit: ['SCOLARITE'], piece: null, actif: true, utilise: false, ...plus };
}

function saisie(plus: Partial<DemandeSaisie>): DemandeSaisie {
  return { ...saisieVide(), message: 'Pour un stage', type: type(), ...plus };
}

describe('Demandes des étudiants', () => {
  it('exige ce que la nature de la demande demande', () => {
    expect(estComplete(saisieVide())).toBeFalse();
    expect(estComplete(saisie({}))).toBeTrue();
    expect(estComplete(saisie({ message: '  ' }))).toBeFalse();
    expect(estComplete(saisie({ type: type({ piece: 'Déclaration de perte' }) }))).toBeFalse();
    expect(estComplete(saisie({ type: type({ nature: 'CONTESTATION' }), pvId: 'p' }))).toBeFalse();
    expect(estComplete(saisie({ type: type({ nature: 'CONTESTATION' }), pvId: 'p', ecId: 'e' }))).toBeTrue();
    expect(estComplete(saisie({ type: type({ nature: 'CHANGEMENT_FILIERE' }) }))).toBeFalse();
    expect(estComplete(saisie({ type: type({ nature: 'TRANSFERT' }), etablissementAccueil: 'Université de Ségou' }))).toBeTrue();
  });

  it("ne propose l'enseignant que pour une contestation, et jamais en dernier", () => {
    expect(servicesAjoutables(type())).toEqual(['PEDAGOGIE', 'DIRECTION']);
    expect(servicesAjoutables(type({ nature: 'CONTESTATION' }))).toEqual(['ENSEIGNANT', 'PEDAGOGIE', 'DIRECTION']);
    expect(erreurCircuit(type({ circuit: [] }))).toContain('au moins un service');
    expect(erreurCircuit(type({ nature: 'CONTESTATION', circuit: ['PEDAGOGIE', 'ENSEIGNANT'] }))).toContain('décide');
    expect(erreurCircuit(type({ nature: 'CONTESTATION', circuit: ['ENSEIGNANT', 'PEDAGOGIE'] }))).toBe('');
  });
});
