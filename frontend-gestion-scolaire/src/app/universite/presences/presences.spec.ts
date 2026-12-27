import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { Observable, firstValueFrom, of, throwError } from 'rxjs';
import { AuthService, Role } from '@core';
import { DroitsService } from '../droits/droits.service';
import { providersDeTest } from '../../../testing/providers-de-test';
import { AppelComponent } from './appel.component';
import { AppelsLocauxService } from './appels-locaux.service';
import { FormulaireJustificatifComponent } from './formulaire-justificatif.component';
import { FeuilleAppelDto, LigneAppelDto } from './presences.model';
import { PresencesService } from './presences.service';

const COUPURE = new Error('Unknown Error', { cause: new HttpErrorResponse({ status: 0 }) });
const REFUS = new Error('Cet appel a été modifié entre-temps.', { cause: new HttpErrorResponse({ status: 409 }) });

function ligne(inscriptionId: string, valeurs: Partial<LigneAppelDto> = {}): LigneAppelDto {
  return { inscriptionId, matricule: inscriptionId, nom: 'Diallo', prenom: 'Awa', statut: null, minutesRetard: null, saisieLe: null, justifiee: false, ...valeurs };
}

function feuille(valeurs: Partial<FeuilleAppelDto> = {}): FeuilleAppelDto {
  return {
    seance: {
      id: 's1', serieId: null, ecId: 'ec1', ecCode: 'INF101', ecIntitule: 'Algorithmique', type: 'TD', enseignantId: 'e1', enseignant: 'Oumar Keita',
      salleId: 'a1', salle: 'A1', groupes: [{ id: 'g1', type: 'TD', code: 'TD1', formationId: 'f1', semestre: 1 }], debut: '2027-01-04T08:00:00',
      fin: '2027-01-04T10:00:00', statut: 'PLANIFIEE', publiee: true, remplacement: null, motif: null, rattrape: null, rattrapeeLe: null, alertes: [],
    },
    ouverture: '2027-01-04T07:45:00', limite: '2099-01-05T10:00:00', version: 0, faitLe: null, faitPar: null, modifiable: true,
    lignes: [ligne('i1'), ligne('i2')], ...valeurs,
  };
}

describe('Appel de l’université', () => {
  let service: jasmine.SpyObj<PresencesService>;
  let compte: string;

  beforeEach(() => {
    localStorage.clear();
    jasmine.clock().install();
    compte = 'u1';
    service = jasmine.createSpyObj<PresencesService>('PresencesService', ['seances', 'feuille', 'enregistrer', 'effacer']);
    service.feuille.and.callFake(() => of(feuille()));
    TestBed.configureTestingModule({
      imports: [AppelComponent],
      providers: [
        ...providersDeTest,
        { provide: PresencesService, useValue: service },
        { provide: AuthService, useValue: { session$: of(null), get sessionValue() { return { userId: compte, role: Role.ENSEIGNANT }; } } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 's1' }), queryParamMap: convertToParamMap({}) } } },
      ],
    });
  });

  afterEach(() => {
    jasmine.clock().uninstall();
    localStorage.clear();
  });

  const saisie = { version: 0, remplacer: false, motif: null, lignes: [{ inscriptionId: 'i1', statut: 'ABSENT' as const, minutesRetard: null }] };

  it('garde l’appel pendant une coupure et l’envoie une seule fois au retour', async () => {
    const locaux = TestBed.inject(AppelsLocauxService);
    service.enregistrer.and.returnValue(throwError(() => COUPURE));
    expect(await firstValueFrom(locaux.enregistrer(feuille(), saisie))).toBeNull();
    expect(locaux.enAttente.length).toBe(1);
    service.enregistrer.and.returnValue(of(feuille({ version: 1 })));
    locaux.envoyer();
    locaux.envoyer();
    expect(locaux.enAttente).toEqual([]);
    expect(service.enregistrer).toHaveBeenCalledTimes(2);
    expect(service.enregistrer.calls.mostRecent().args).toEqual(['s1', saisie]);
  });

  it('un refus au retour de la connexion attend une décision, sans insister', async () => {
    const locaux = TestBed.inject(AppelsLocauxService);
    service.enregistrer.and.returnValue(throwError(() => COUPURE));
    await firstValueFrom(locaux.enregistrer(feuille(), saisie));
    service.enregistrer.and.returnValue(throwError(() => REFUS));
    locaux.envoyer();
    locaux.envoyer();
    expect(locaux.enAttente[0].refus).toContain('modifié');
    expect(service.enregistrer).toHaveBeenCalledTimes(2);
  });

  it('explique un appel fait à temps mais transmis après la limite', async () => {
    jasmine.clock().mockDate(new Date(2027, 0, 5, 9, 0));
    const locaux = TestBed.inject(AppelsLocauxService);
    service.enregistrer.and.returnValue(throwError(() => COUPURE));
    await firstValueFrom(locaux.enregistrer(feuille({ limite: '2027-01-05T10:00:00' }), saisie));
    jasmine.clock().mockDate(new Date(2027, 0, 6, 9, 0));
    service.enregistrer.and.returnValue(of(feuille({ version: 1 })));
    locaux.envoyer();
    expect(service.enregistrer.calls.mostRecent().args[1].motif).toBe('Appel saisi sans connexion le 05/01/2027 à 09:00, transmis ensuite.');
    expect(service.enregistrer.calls.mostRecent().args[1].saisiLe).toBe('2027-01-05T09:00:00');
  });

  it('relit la dernière copie sans connexion, mais pas celle d’un autre compte', async () => {
    const locaux = TestBed.inject(AppelsLocauxService);
    await firstValueFrom(locaux.feuille('s1'));
    service.feuille.and.returnValue(throwError(() => COUPURE));
    expect((await firstValueFrom(locaux.feuille('s1'))).seance.id).toBe('s1');
    compte = 'u2';
    await expectAsync(firstValueFrom(locaux.feuille('s1') as Observable<unknown>)).toBeRejectedWithError(/Pas de connexion/);
  });

  function ecran() {
    const fixture = TestBed.createComponent(AppelComponent);
    fixture.detectChanges();
    return { c: fixture.componentInstance, fixture };
  }

  it('n’enregistre qu’un appel complet, et reprend une saisie interrompue', () => {
    const { c, fixture } = ecran();
    c.choisir(c.feuille!.lignes[0], 'RETARD');
    fixture.detectChanges();
    const bouton = () => (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('.appel-actions .btn-primary')!;
    expect(bouton().disabled).toBeTrue();
    const reprise = ecran().c;
    expect([reprise.feuille!.lignes[0].statut, reprise.aRemplir]).toEqual(['RETARD', 1]);
    c.completer();
    fixture.detectChanges();
    expect(c.feuille!.lignes.map((l) => l.statut)).toEqual(['RETARD', 'PRESENT']);
    expect(bouton().disabled).toBeFalse();
    c.feuille!.lignes[0].minutesRetard = 200;
    expect(c.retardsValides).toBeFalse();
  });

  it('se ferme à la fin du cours pour l’enseignant, pas pour le personnel', () => {
    service.feuille.and.callFake(() => of(feuille({ limite: '2020-01-01T10:00:00' })));
    const { c, fixture } = ecran();
    const texte = () => (fixture.nativeElement as HTMLElement).textContent;
    expect(c.modifiable).toBeFalse();
    expect(texte()).toContain('adressez-vous à la scolarité');
    expect(texte()).not.toContain('Enregistrer l\'appel');
    spyOn(TestBed.inject(DroitsService), 'peut').and.returnValue(true);
    (c as { personnel: boolean }).personnel = true;
    expect([c.modifiable, c.motifExige]).toEqual([true, true]);
  });

  it('après une correction faite ailleurs, propose de choisir au lieu d’écraser', () => {
    const { c, fixture } = ecran();
    c.completer();
    service.enregistrer.and.returnValue(throwError(() => REFUS));
    service.feuille.and.callFake(() => of(feuille({ version: 3 })));
    c.enregistrer();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Le remplacer par le mien');
    c.enregistrer(true);
    expect(service.enregistrer.calls.mostRecent().args[1].remplacer).toBeTrue();
  });

  it('un justificatif d’étudiant demande un document et une date passée', () => {
    const c = TestBed.createComponent(FormulaireJustificatifComponent).componentInstance;
    c.saisie = { matricule: null, debut: c.jour, fin: '', motif: 'Maladie', fichier: null };
    expect(c.valide).toBeFalse();
    c.guichet = true;
    expect(c.valide).toBeTrue();
    c.saisie.debut = '2999-01-01';
    expect(c.valide).toBeFalse();
  });
});
