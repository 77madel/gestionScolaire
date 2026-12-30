import { ChiffresDto, ClasseResultatsDto, enNote, lignesResultats, trancheDeNotes } from './pilotage-ecole.model';

describe('Résultats par classe et par matière', () => {
  const chiffres = (notes: number): ChiffresDto => ({ notes, moyenne: 12, min: 8, max: 16, reussite: 80, repartition: [0, 0, 0, 0, 1, 2, 1, 1, 0, 0] });
  const classe = (id: string, generale: ChiffresDto | null): ClasseResultatsDto => ({
    classeId: id, classe: `Classe ${id}`, niveau: '7e année', bareme: 20, eleves: 6, generale, publies: 0,
    matieres: [{ matiereId: 'm', matiere: 'Maths', enseignant: 'Moussa Diarra', chiffres: chiffres(5) }, { matiereId: 'f', matiere: 'Français', enseignant: '', chiffres: chiffres(4) }],
  });

  it('montre les classes, puis les matières de la classe choisie', () => {
    const classes = [classe('a', chiffres(6)), classe('b', chiffres(5))];
    expect(lignesResultats(classes, '', '').map((l) => l.titre)).toEqual(['Classe a', 'Classe b']);
    expect(lignesResultats(classes, '', '')[1].detail).toBe("6 élèves aujourd'hui");
    expect(lignesResultats(classes, 'a', '').map((l) => l.titre)).toEqual(['Maths', 'Français']);
    expect(lignesResultats(classes, 'a', '')[1].detail).toBe('Sans enseignant');
    expect(lignesResultats(classes, '', 'm').map((l) => l.titre)).toEqual(['Classe a', 'Classe b']);
  });

  it('montre ses matières à un enseignant sans moyenne générale', () => {
    expect(lignesResultats([classe('a', null)], '', '').map((l) => l.titre)).toEqual(['Classe a, Maths', 'Classe a, Français']);
  });

  it('écrit les tranches et les notes', () => {
    expect(trancheDeNotes(5, 20)).toBe('de 10 à 12');
    expect(trancheDeNotes(9, 10)).toBe('de 9 à 10');
    expect(enNote(14.5)).toBe('14,50');
    expect(enNote(null)).toBe('');
  });
});
