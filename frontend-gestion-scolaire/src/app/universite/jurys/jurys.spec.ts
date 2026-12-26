import { EtatUe } from '../evaluations/evaluations.model';
import { filtrer } from './deliberation.component';
import { EtudiantJuryDto, pointsManquants, uesLimites } from './jurys.model';

function etudiant(nom: string, ues: [EtatUe, number | null][], autres: Partial<EtudiantJuryDto> = {}): EtudiantJuryDto {
  return {
    inscriptionId: nom, matricule: `M-${nom}`, nom, prenom: 'Awa', niveau: 1, seuil: 10, points: [], manquants: 0, detteMax: 0,
    proposee: 'RATTRAPAGE', possibles: ['RATTRAPAGE'], decision: null, motif: null,
    resultat: {
      moyenne: 10, creditsAcquis: 0, credits: 30, complet: true,
      ues: ues.map(([etat, moyenne], i) => ({ ueId: `${i}`, code: `UE${i}`, intitule: '', credits: 6, moyenne, etat, ecs: [] })),
    },
    ...autres,
  };
}

describe('Jurys université', () => {
  it('signale les UE manquées d’un point ou moins', () => {
    const e = etudiant('Bah', [['NON_VALIDEE', 9], ['NON_VALIDEE', 8.99], ['VALIDEE', 10], ['COMPENSEE', 9.5], ['INCOMPLETE', null]]);
    expect(uesLimites(e).map((ue) => ue.code)).toEqual(['UE0']);
    expect(pointsManquants(e, e.resultat.ues[1])).toBe(1.01);
    // Au-dessus de la moyenne mais bloquée par une note éliminatoire : aucun point ne manque.
    expect(pointsManquants(e, e.resultat.ues[2])).toBe(0);
  });

  it('filtre les étudiants selon ce que le jury regarde', () => {
    const tous = [etudiant('Bah', [['NON_VALIDEE', 9.5]]), etudiant('Diallo', [['VALIDEE', 12]], { decision: 'VALIDE' }),
      etudiant('Keita', [['NON_VALIDEE', 4]], { decision: 'AJOURNE', motif: 'Absences' })];
    const noms = (vue: Parameters<typeof filtrer>[1], mot = '') => filtrer(tous, vue, mot).map((e) => e.nom);
    expect(noms('limites')).toEqual(['Bah']);
    expect(noms('adecider')).toEqual(['Bah']);
    expect(noms('ecarts')).toEqual(['Keita']);
    expect(noms('tous', 'awa dia')).toEqual(['Diallo']);
  });
});
