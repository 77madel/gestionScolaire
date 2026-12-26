import { CandidatDto, editables, filtrerCandidats } from './diplomes.model';

function candidat(nom: string, bloquants: string[], documents: CandidatDto['documents'] = []): CandidatDto {
  return { inscriptionId: nom, matricule: `M-${nom}`, nom, prenom: 'Awa', credits: 180, requis: 180, moyenne: null, mention: null, semestres: [], quitus: [], bloquants, documents };
}

describe('Diplômes université', () => {
  const pret = candidat('Bah', []);
  const bloque = candidat('Diallo', ['Quitus à recevoir : Bibliothèque.']);
  const diplome = candidat('Keita', ['Il reste 5 000 FCFA à payer.'], [{ id: '1', type: 'DIPLOME', numero: 'DI-2026-00001' }]);
  const tous = [pret, bloque, diplome];

  it('filtre les dossiers', () => {
    expect(filtrerCandidats(tous, 'prets', '')).toEqual([pret]);
    expect(filtrerCandidats(tous, 'bloques', 'awa dia')).toEqual([bloque]);
  });

  it('n’édite que les dossiers prêts, et réimprime ce qui existe déjà', () => {
    expect(editables(tous, 'DIPLOME')).toEqual([pret, diplome]);
    expect(editables(tous, 'ATTESTATION')).toEqual([pret]);
  });

  it('attend le diplôme avant son supplément', () => {
    expect(editables(tous, 'SUPPLEMENT')).toEqual([]);
    const complet = candidat('Sow', [], diplome.documents);
    expect(editables([complet], 'SUPPLEMENT')).toEqual([complet]);
  });
});
