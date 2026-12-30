import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { BehaviorSubject } from 'rxjs';
import { AuthService } from '../service/auth.service';
import { CaisseHorsLigneService } from './caisse-hors-ligne.service';
import { InscriptionsHorsLigneService } from './inscriptions-hors-ligne.service';
import { PreparationCaisseDto } from './sans-internet.model';

const PREPARATION: PreparationCaisseDto = {
  ouverte: true, serie: 'B', dernier: 7, ecole: 'École', adresse: null, telephone: null, anneeScolaireId: 'an', annee: '2026-2027',
  eleves: [{ id: 'e1', matricule: 'M-1', nom: 'Touré', prenom: 'Aïcha', classe: '7e A', reste: 30000, sansTarif: false, enAttente: false }],
};

describe('CaisseHorsLigneService', () => {
  let caisse: CaisseHorsLigneService, fiches: InscriptionsHorsLigneService, http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    const session = { userId: 'u1' };
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), { provide: AuthService, useValue: { sessionValue: session, session$: new BehaviorSubject(session) } }] });
    fiches = TestBed.inject(InscriptionsHorsLigneService);
    caisse = TestBed.inject(CaisseHorsLigneService);
    http = TestBed.inject(HttpTestingController);
    caisse.preparer().subscribe();
    http.expectOne((r) => r.url.endsWith('/preparer')).flush(PREPARATION);
  });
  afterEach(() => localStorage.clear());

  const coupure = { status: 0, statusText: 'coupé' };

  it('numérote sans trou, baisse le reste et garde le reçu tant que le serveur ne répond pas', () => {
    const premier = caisse.encaisser(caisse.chercher('aicha')[0], 10000, null);
    expect(premier.numeroRecu).toContain('-B-0008');
    http.expectOne((r) => r.url.endsWith('/sans-internet')).flush(null, coupure);
    const eleve = caisse.chercher('toure m-1')[0];
    expect(eleve.reste).toBe(20000);
    expect(caisse.encaisser(eleve, 5000, null).numeroRecu).toContain('-B-0009');
    expect(caisse.enAttente.length).toBe(2);
  });

  it("oublie le reçu arrivé, et garde la raison d'un refus", () => {
    caisse.encaisser(caisse.chercher('aicha')[0], 1000, null);
    http.expectOne((r) => r.url.endsWith('/sans-internet')).flush({ statut: 'A_VERIFIER' });
    expect(caisse.enAttente).toEqual([]);
    caisse.encaisser(caisse.chercher('aicha')[0], 1000, null);
    http.expectOne((r) => r.url.endsWith('/sans-internet')).flush({ message: 'non' }, { status: 409, statusText: 'Conflict' });
    expect(caisse.enAttente[0].refus).toBeTruthy();
  });

  it("attend la fiche d'un nouvel élève avant d'envoyer son reçu", () => {
    fiches.enregistrer({ id: 'c', nom: '7e A', niveauId: 'n', niveau: '7e' }, { nom: 'Sy', prenom: 'Ina' } as never).subscribe();
    http.expectOne((r) => r.url.endsWith('/inscriptions/sans-internet')).flush(null, coupure);
    caisse.encaisser(caisse.chercher('ina')[0], 2000, null);
    http.expectNone((r) => r.url.endsWith('/caisses/sans-internet'));
    fiches.envoyer();
    http.expectOne((r) => r.url.endsWith('/inscriptions/sans-internet')).flush({ eleveId: 'x', inscriptionId: 'i', doublons: [] });
    http.expectOne((r) => r.url.endsWith('/caisses/sans-internet')).flush({ statut: 'ENREGISTRE' });
    expect(caisse.enAttente).toEqual([]);
  });
});
