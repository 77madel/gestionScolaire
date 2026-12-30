import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { allIcons } from 'angular-feather/icons';
import { of } from 'rxjs';
import { AnneeScolaireDto, AuthService, DroitsEcoleService, EleveDto, EleveService, FraisService, RecuDto, Role, SituationPaiementDto } from '@core';
import { EncaisserComponent } from './encaisser.component';

describe('EncaisserComponent', () => {
  let service: jasmine.SpyObj<FraisService>;

  const situation = (complement: Partial<SituationPaiementDto> = {}) =>
    ({
      inscriptionId: 'i1', grilleTarifaireAbsente: false, resteAPayer: 50000, echeances: [],
      postes: [{ type: 'TRANCHE_SCOLARITE', brut: 60000, reductions: 0, du: 60000, paye: 20000, reste: 40000 }, { type: 'TENUE', brut: 10000, reductions: 0, du: 10000, paye: 0, reste: 10000 }],
      prisesEnCharge: [{ id: 'p1', type: 'ETAT', organisme: 'Académie', frais: 'TRANCHE_SCOLARITE', montant: 30000, paye: 5000, reste: 25000 }], ...complement,
    }) as SituationPaiementDto;

  const creer = (role: Role, s = situation()) => {
    service = jasmine.createSpyObj<FraisService>('FraisService', ['encaisser', 'situation', 'recus']);
    service.encaisser.and.returnValue(of({ parts: [] } as unknown as RecuDto));
    service.situation.and.returnValue(of(s));
    service.recus.and.returnValue(of([]));
    TestBed.configureTestingModule({
      imports: [FeatherModule.pick(allIcons)],
      providers: [
        provideZonelessChangeDetection(), provideRouter([]), { provide: FraisService, useValue: service }, { provide: EleveService, useValue: {} },
        { provide: AuthService, useValue: { sessionValue: { role } } }, { provide: DroitsEcoleService, useValue: { peut: () => true } },
      ],
    });
    const c = TestBed.createComponent(EncaisserComponent).componentInstance;
    c.annee = { id: 'a1' } as AnneeScolaireDto;
    c.eleve = { id: 'e1' } as EleveDto;
    c.actualiser(s);
    return c;
  };

  it('plafonne selon ce qui est payé', () => {
    const c = creer(Role.SECRETARIAT);
    expect(c.plafond).toBe(50000);
    c.objet = 'TENUE';
    expect(c.plafond).toBe(10000);
    c.objet = 'p1';
    expect(c.plafond).toBe(25000);
  });

  it('ne plafonne pas sans tarif, mais demande le frais', () => {
    const c = creer(Role.SECRETARIAT, situation({ grilleTarifaireAbsente: true }));
    expect(c.objet).toBe('TRANCHE_SCOLARITE');
    expect(c.plafond).toBeNull();
  });

  it('garde la date du jour pour les espèces, sauf pour la direction', () => {
    const c = creer(Role.SECRETARIAT);
    c.date = '2026-01-01';
    c.changerMode();
    expect(c.date).toBe(c.jour);
    TestBed.resetTestingModule();
    expect(creer(Role.ADMINISTRATEUR).dateFixe).toBeFalse();
  });

  it("envoie l'organisme qui paie, sans type de frais", () => {
    const c = creer(Role.SECRETARIAT);
    c.objet = 'p1';
    c.montant = 25000;
    c.encaisser();
    expect(service.encaisser).toHaveBeenCalledOnceWith(jasmine.objectContaining({ type: null, priseEnChargeId: 'p1', montant: 25000, reference: null }));
  });
});
