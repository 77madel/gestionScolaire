import { TestBed, fakeAsync, tick } from '@angular/core/testing';
import { of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { InscriptionDto } from '../scolarite.model';
import { ScolariteService } from '../scolarite.service';
import { CaisseComponent } from './caisse.component';
import { CompteEtudiantComponent } from './compte-etudiant.component';
import { CaisseDetailDto, CompteDto, LigneSituationDto, RemiseDto, etatEcheance } from './finances.model';
import { FinancesService } from './finances.service';
import { RemisesComponent } from './remises.component';
import { SituationComponent } from './situation.component';

const compte = (valeurs: Partial<CompteDto>): CompteDto => ({ frais: 50000, remises: 0, du: 50000, verse: 0, reste: 50000, avance: 0, retard: 0, ...valeurs });

describe('Finances université', () => {
  it('une échéance est réglée, en retard ou à venir', () => {
    const e = { date: '2027-01-15', montant: 100, regle: 100, enRetard: false };
    expect(etatEcheance(e).libelle).toBe('Réglée');
    expect(etatEcheance({ ...e, regle: 40, enRetard: true }).libelle).toBe('En retard');
    expect(etatEcheance({ ...e, regle: 40 }).libelle).toBe('À venir');
  });

  describe('compte d’un étudiant', () => {
    function creer(statut: 'EN_ATTENTE' | 'VALIDEE' = 'EN_ATTENTE') {
      const service = jasmine.createSpyObj('FinancesService', ['verser', 'reglage', 'fixerEcheancier']);
      service.reglage.and.returnValue(of({ statuts: ['Normal', 'Étranger'] }));
      const inscription = {
        id: 'i1', statut, statutTarif: 'Normal', compte: compte({ verse: 20000, reste: 30000 }), avanceAilleurs: 0, echeancierPersonnel: false,
        echeances: [{ date: '2027-01-15', montant: 50000, regle: 20000, enRetard: false }], versements: [], remises: [],
      } as unknown as InscriptionDto;
      service.verser.and.returnValue(of(inscription));
      TestBed.configureTestingModule({
        imports: [CompteEtudiantComponent],
        providers: [...providersDeTest, { provide: FinancesService, useValue: service }, { provide: ScolariteService, useValue: { peut: (d: string) => !['PAIEMENTS_ANNULER', 'INSCRIPTIONS_DEROGER'].includes(d), estDirection: false } }],
      });
      const fixture = TestBed.createComponent(CompteEtudiantComponent);
      fixture.componentRef.setInput('inscription', inscription);
      fixture.detectChanges();
      return { c: fixture.componentInstance, service, fixture };
    }

    it('un trop-perçu se déclare, et les espèces sont du jour', () => {
      const { c, service } = creer();
      c.ouvrirVersement();
      expect(c.tropVerse).toBe(0);
      c.versement = { ...c.versement, montant: 35000, date: '2020-01-01' };
      expect(c.tropVerse).toBe(5000);
      c.enregistrerVersement();
      expect(service.verser.calls.mostRecent().args[1]).toEqual({ montant: 35000, mode: 'ESPECES', reference: null, date: c.jour, avance: false });
    });

    it('un nouvel échéancier reprend ce qui manque', () => {
      const { c } = creer();
      c.ouvrirEcheancier();
      c.echeances[0].montant = 10000;
      c.ajouterEcheance();
      expect(c.echeances[1].montant).toBe(40000);
      expect(c.totalEcheances).toBe(50000);
    });

    it('la scolarité ne change pas le statut d’une inscription validée', () => {
      expect(creer().c.statutModifiable).toBeTrue();
      TestBed.resetTestingModule();
      expect(creer('VALIDEE').c.statutModifiable).toBeFalse();
    });
  });

  it('ne relance que les retards choisis sous le même filtre, jamais un étudiant sorti', fakeAsync(() => {
    const service = jasmine.createSpyObj('FinancesService', ['situation']);
    const ligne = (id: string, valeurs: Partial<LigneSituationDto>): LigneSituationDto =>
      ({ inscriptionId: id, matricule: id, nom: id, prenom: '', formation: 'Info', situation: 'PRESENT', compte: compte({ retard: 1000 }), ...valeurs }) as LigneSituationDto;
    service.situation.and.returnValue(of({ total: compte({}), formations: {}, nombre: 4, lignes: [ligne('A', {}), ligne('B', { formation: 'Droit' }), ligne('C', { situation: 'SORTI' }), ligne('D', { compte: compte({}) })] }));
    TestBed.configureTestingModule({ imports: [SituationComponent], providers: [...providersDeTest, { provide: FinancesService, useValue: service }] });
    const c = TestBed.createComponent(SituationComponent).componentInstance;
    c.charger({ id: 'a1' } as never);
    tick(300);
    c.cocherTous();
    expect(c.choisies).toEqual(['A', 'B']);
    c.aller(1);
    tick(300);
    expect(c.choisies).toEqual(['A', 'B']);
    c.formation = 'f1';
    c.filtrer();
    tick(300);
    expect(c.choisies).toEqual([]);
  }));

  it('un écart de caisse demande une explication', () => {
    const ouverte = { caisse: { id: 'k', jour: '2026-12-26', fond: 0, attendu: 5000, totaux: [], fermeeLe: null }, lignes: [] } as unknown as CaisseDetailDto;
    TestBed.configureTestingModule({
      imports: [CaisseComponent],
      providers: [...providersDeTest, { provide: FinancesService, useValue: { maCaisse: () => of({ exigee: true, fermeeAujourdhui: false, ouverte }), caisses: () => of([]) } }],
    });
    const fixture = TestBed.createComponent(CaisseComponent);
    fixture.componentInstance.fermeture = { compte: 4000, explication: '' };
    fixture.detectChanges();
    expect(fixture.componentInstance.ecart(ouverte.caisse)).toBe(-1000);
    expect((fixture.nativeElement as HTMLElement).querySelector('#explication')).not.toBeNull();
  });

  it('celui qui a saisi une aide ne voit pas le bouton Valider', () => {
    const remise = (mienne: boolean) => ({ id: String(mienne), nom: 'Diallo', prenom: 'Awa', matricule: 'M', type: 'BOURSE', statut: 'A_VALIDER', montant: 1000, mienne }) as RemiseDto;
    TestBed.configureTestingModule({
      imports: [RemisesComponent],
      providers: [...providersDeTest, { provide: FinancesService, useValue: {} }, { provide: ScolariteService, useValue: { estDirection: true, peut: () => true, annees: () => of([]) } }],
    });
    const fixture = TestBed.createComponent(RemisesComponent);
    fixture.componentInstance.remises = [remise(true), remise(false)];
    fixture.detectChanges();
    const boutons = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).filter((b) => b.textContent?.trim() === 'Valider');
    expect(boutons.length).toBe(1);
  });
});
