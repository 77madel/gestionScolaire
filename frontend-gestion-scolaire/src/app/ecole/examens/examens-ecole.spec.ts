import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { CandidatDto, CandidatsDto, ExamensEcoleService, FiliereService } from '@core';
import { providersDeTest } from '../../../testing/providers-de-test';
import { CandidatsExamenComponent } from './candidats-examen.component';
import { SaisieCopiesComponent } from './saisie-copies.component';

const candidat = (id: string, plus: Partial<CandidatDto> = {}): CandidatDto => ({
  id, eleveId: `e${id}`, matricule: `M${id}`, matriculeOfficiel: null, nom: 'Diarra', prenom: 'Fély', dateNaissance: '2010-01-01', lieuNaissance: 'Ségou', sexe: 'F', classeId: 'c', classe: '9e A', filiereId: null, filiere: null,
  centre: null, numeroPlace: null, statut: 'COMPLET', anomalies: [], aComparer: false, remarque: null, transmisLe: null, resultat: null, mention: null, ...plus,
});

describe('Examens de l’école', () => {
  let service: jasmine.SpyObj<ExamensEcoleService>;

  beforeEach(() => {
    service = jasmine.createSpyObj('ExamensEcoleService', ['saisirResultats', 'copies', 'noter', 'rendre']);
    service.saisirResultats.and.returnValue(of(undefined));
    const filieres = jasmine.createSpyObj('FiliereService', ['findAll']);
    filieres.findAll.and.returnValue(of([]));
    TestBed.configureTestingModule({ providers: [...providersDeTest, { provide: ExamensEcoleService, useValue: service }, { provide: FiliereService, useValue: filieres }] });
  });

  function candidats(...liste: CandidatDto[]): CandidatsExamenComponent {
    const fixture = TestBed.createComponent(CandidatsExamenComponent);
    fixture.componentRef.setInput('donnees', { session: { id: 's', type: 'DEF', libelle: 'DEF', centre: null }, candidats: liste, nouveaux: 0 } as unknown as CandidatsDto);
    fixture.detectChanges();
    return fixture.componentInstance;
  }

  it('cherche sans tenir compte des accents et filtre par état du dossier', () => {
    const c = candidats(candidat('1'), candidat('2', { prenom: 'Ali', statut: 'ANOMALIE', anomalies: ['Il manque la photo'] }));
    c.recherche = 'fely';
    expect(c.visibles.map((x) => x.id)).toEqual(['1']);
    c.recherche = '';
    c.vue = 'ANOMALIE';
    expect(c.visibles.map((x) => x.id)).toEqual(['2']);
    c.cocherTout(true);
    expect([...c.coches]).toEqual(['2']);
  });

  it('n’envoie que les résultats changés', () => {
    const c = candidats(candidat('1', { resultat: 'ADMIS', mention: 'Bien' }), candidat('2'));
    c.saisir();
    c.saisie!['2'].resultat = 'AJOURNE';
    c.enregistrerResultats();
    expect(service.saisirResultats).toHaveBeenCalledOnceWith('s', [{ candidatId: '2', resultat: 'AJOURNE', mention: null }]);
    expect(c.saisie).toBeNull();
  });

  it('des notes rendues ne changent plus pour l’enseignant, mais l’école peut corriger', () => {
    service.copies.and.returnValue(of({ epreuveId: 'x', session: 'Bac blanc', matiere: 'Maths', bareme: 20, rendueLe: '2027-01-01T10:00:00', copies: [{ code: 'AB12', valeur: 12, absent: false }, { code: 'CD34', valeur: null, absent: true }] }));
    for (const enseignant of [true, false]) {
      const fixture = TestBed.createComponent(SaisieCopiesComponent);
      fixture.componentRef.setInput('epreuve', 'x');
      fixture.componentRef.setInput('enseignant', enseignant);
      fixture.detectChanges();
      expect(fixture.componentInstance.ferme).toBe(enseignant);
      expect(fixture.componentInstance.faites).toBe(2);
    }
  });
});
