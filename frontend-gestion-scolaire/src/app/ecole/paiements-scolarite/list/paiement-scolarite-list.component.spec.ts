import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import {
  AnneeScolaireService,
  AuthService,
  ClasseService,
  DepenseService,
  DroitsEcoleService,
  EleveDto,
  EleveService,
  NiveauService,
  PaiementScolariteService,
  Role,
  SituationPaiementDto,
  TypePaiement,
} from '@core';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { importProvidersFrom } from '@angular/core';
import { provideRouter } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { allIcons } from 'angular-feather/icons';
import { TranslateModule } from '@ngx-translate/core';
import { PaiementScolariteListComponent } from './paiement-scolarite-list.component';

/** Une nouvelle facture ne peut pas dépasser ce qui reste dû : le reliquat est proposé, et un type soldé est bloqué. */
describe('PaiementScolariteListComponent - plafond au reliquat', () => {
  function situation(partiel: Partial<SituationPaiementDto>): SituationPaiementDto {
    return {
      eleveId: 'e1', anneeScolaireId: 'a1',
      montantDuInscription: 5000, montantPayeInscription: 0,
      montantDuScolarite: 100000, montantPayeScolarite: 0,
      montantDuTotal: 105000, montantPayeTotal: 0, resteAPayer: 105000, pourcentagePaye: 0,
      montantAttenduADate: 5000, enRetard: false, grilleTarifaireAbsente: false, echeances: [],
      ...partiel,
    };
  }

  function creer(s: SituationPaiementDto) {
    const paiementService = jasmine.createSpyObj('PaiementScolariteService',
      ['findByEleveEtAnnee', 'situation', 'alertes', 'enregistrer', 'situationParClasse', 'statistiques', 'demanderAnnulation', 'repondreAnnulation', 'telechargerRecu']);
    paiementService.findByEleveEtAnnee.and.returnValue(of([]));
    paiementService.situation.and.returnValue(of(s));
    paiementService.alertes.and.returnValue(of([]));
    const anneeService = jasmine.createSpyObj('AnneeScolaireService', ['findAll', 'findActive']);
    anneeService.findAll.and.returnValue(of([]));
    anneeService.findActive.and.returnValue(of({ id: 'a1' }));
    const niveauService = jasmine.createSpyObj('NiveauService', ['findAll']);
    niveauService.findAll.and.returnValue(of([]));
    const classeService = jasmine.createSpyObj('ClasseService', ['findByAnneeScolaire']);
    classeService.findByAnneeScolaire.and.returnValue(of({ content: [] }));

    TestBed.configureTestingModule({
      imports: [PaiementScolariteListComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        importProvidersFrom(FeatherModule.pick(allIcons)),
        importProvidersFrom(TranslateModule.forRoot()),
        { provide: PaiementScolariteService, useValue: paiementService },
        { provide: AnneeScolaireService, useValue: anneeService },
        { provide: NiveauService, useValue: niveauService },
        { provide: ClasseService, useValue: classeService },
        { provide: EleveService, useValue: jasmine.createSpyObj('EleveService', ['findAll']) },
        { provide: DepenseService, useValue: jasmine.createSpyObj('DepenseService', ['statistiques']) },
        { provide: AuthService, useValue: { sessionValue: { role: Role.SECRETARIAT } } },
        { provide: DroitsEcoleService, useValue: { peut: () => true } },
      ],
    });
    const fixture = TestBed.createComponent(PaiementScolariteListComponent);
    fixture.detectChanges();
    const composant = fixture.componentInstance;
    composant.selectionnerEleve({ id: 'e1', nom: 'Diallo', prenom: 'Awa' } as EleveDto);
    fixture.detectChanges();
    return { fixture, composant, paiementService };
  }

  it('propose le reliquat de scolarité comme montant', () => {
    const { composant } = creer(situation({ montantPayeScolarite: 70000 }));
    composant.nouveauType = TypePaiement.TRANCHE_SCOLARITE;
    composant.proposerReliquat();

    expect(composant.reliquatType).toBe(30000);
    expect(composant.nouveauMontant).toBe(30000);
    expect(composant.montantInvalide).toBeFalse();
  });

  it('affiche le reste à payer sous le montant, avec un bouton pour remettre le reliquat', () => {
    const { fixture, composant } = creer(situation({ montantPayeScolarite: 70000 }));
    composant.nouveauType = TypePaiement.TRANCHE_SCOLARITE;
    composant.nouveauMontant = 10000;
    fixture.detectChanges();

    const texte: string = fixture.nativeElement.textContent;
    expect(texte).toMatch(/Reste à payer : 30.000 FCFA/);
    const bouton = Array.from(fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>)
      .find((b) => b.textContent?.includes('Mettre le reliquat'));
    expect(bouton).toBeTruthy();
    bouton!.click();
    expect(composant.nouveauMontant).toBe(30000);
  });

  it('explique pourquoi le reste à payer est inconnu sans tarif configuré', () => {
    const { fixture } = creer(situation({ grilleTarifaireAbsente: true }));
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Reste à payer inconnu');
  });

  it('refuse un montant supérieur au reliquat et ne l\'envoie pas au serveur', () => {
    const { fixture, composant, paiementService } = creer(situation({ montantPayeScolarite: 70000 }));
    composant.nouveauType = TypePaiement.TRANCHE_SCOLARITE;
    composant.nouveauMontant = 50000;
    fixture.detectChanges();

    expect(composant.montantDepasseReliquat).toBeTrue();
    expect(composant.montantInvalide).toBeTrue();
    expect(fixture.nativeElement.textContent).toContain('ne peut pas dépasser le reste à payer');
    composant.enregistrer();
    expect(paiementService.enregistrer).not.toHaveBeenCalled();
  });

  it('bloque une nouvelle facture quand la scolarité est déjà entièrement payée', () => {
    const { fixture, composant, paiementService } = creer(situation({ montantPayeScolarite: 100000 }));
    composant.nouveauType = TypePaiement.TRANCHE_SCOLARITE;
    composant.proposerReliquat();
    composant.nouveauMontant = 10000;
    fixture.detectChanges();

    expect(composant.typeSolde).toBeTrue();
    expect(composant.montantInvalide).toBeTrue();
    expect(fixture.nativeElement.textContent).toContain('La scolarité est déjà entièrement payée');
    composant.enregistrer();
    expect(paiementService.enregistrer).not.toHaveBeenCalled();
  });

  it('calcule le reliquat par type : inscription encore due même si la scolarité est soldée', () => {
    const { composant } = creer(situation({ montantPayeScolarite: 100000, montantPayeInscription: 2000 }));
    composant.nouveauType = TypePaiement.FRAIS_INSCRIPTION;

    expect(composant.reliquatType).toBe(3000);
    expect(composant.typeSolde).toBeFalse();
  });

  it("n'applique aucun plafond sans grille tarifaire", () => {
    const { composant } = creer(situation({ grilleTarifaireAbsente: true, montantDuScolarite: 0 }));
    composant.nouveauType = TypePaiement.TRANCHE_SCOLARITE;
    composant.nouveauMontant = 999999;

    expect(composant.reliquatType).toBeNull();
    expect(composant.montantInvalide).toBeFalse();
  });
});
