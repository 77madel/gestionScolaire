import { EnqueteDto, portee, questions } from './avis.model';

describe('Avis des étudiants', () => {
  it('dit sur quoi porte une enquête', () => {
    expect(portee({ formation: null, semestre: null } as EnqueteDto)).toBe("Toutes les formations, toute l'année");
    expect(portee({ formation: 'Licence de gestion', semestre: 2 } as EnqueteDto)).toBe('Licence de gestion, second semestre');
  });

  it('lit une question par ligne', () => {
    expect(questions(' Clair ?\n\n  Utile ? \n')).toEqual(['Clair ?', 'Utile ?']);
  });
});
