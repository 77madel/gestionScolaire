import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import Swal from 'sweetalert2';
import { providersDeTest } from '../../testing/providers-de-test';
import { CandidatureComponent } from './admissions/candidature.component';
import { AnneeDetailComponent } from './annees/annee-detail.component';
import { bornesAnnee, bornesCampagne, decaler } from './bornes-dates';
import { InscriptionDetailComponent } from './inscriptions/inscription-detail.component';
import { CompteDto } from './finances/finances.model';
import { FinancesService } from './finances/finances.service';
import { CandidatureEnLigneComponent } from './candidature-en-ligne/candidature-en-ligne.component';
import { CartesComponent } from './cartes/cartes.component';
import { DepartsComponent } from './departs/departs.component';
import { DossierEnLigneDto } from './candidature-en-ligne/candidature-en-ligne.service';
import { ReinscriptionsComponent, etatReinscription } from './inscriptions/reinscriptions.component';
import { ImportClasseurComponent } from './import-classeur.component';
import { AnneeDetailDto, AnneeDto, AttenduDto, CarteDto, DepartDto, EtudiantTrouveDto, InscriptionDto, PieceDeposeeDto, RapportImportDto, niveauxDe } from './scolarite.model';
import { ScolariteService } from './scolarite.service';
import { UniversiteService } from './universite.service';

/** Droits de départ de la scolarité, sans ceux de la direction. */
const sansDirection = (droit: string) => !['INSCRIPTIONS_DEROGER', 'DEPARTS_DECIDER'].includes(droit);

function route(valeurs: Record<string, string>) {
  const paramMap = convertToParamMap(valeurs);
  return { provide: ActivatedRoute, useValue: { paramMap: of(paramMap), snapshot: { paramMap } } };
}

function compte(verse: number): CompteDto {
  return { frais: 50000, remises: 0, du: 50000, verse, reste: 50000 - verse, avance: 0, retard: 0 };
}

const finances = { provide: FinancesService, useValue: { reglage: () => of({ statuts: ['Normal'] }) } };

function bouton(fixture: ComponentFixture<unknown>, texte: string): HTMLButtonElement | undefined {
  return Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).find((b) => b.textContent?.trim() === texte);
}

describe('Scolarité université', () => {
  it('compte une année d’études pour deux semestres', () => {
    expect(niveauxDe(6)).toEqual([1, 2, 3]);
    expect(niveauxDe(3)).toEqual([1, 2]);
  });

  describe('bornes des calendriers', () => {
    it('l’année 2026-2027 ne propose ni 2025 ni 2028', () => {
      const saisie = { libelle: '2026-2027', dateDebut: '', dateFin: '' };
      expect(bornesAnnee(saisie)?.debut).toEqual({ min: '2026-01-01', max: '2027-07-04' });
      expect(bornesAnnee(saisie)?.fin.max).toBe('2027-12-31');
      expect(bornesAnnee({ ...saisie, dateDebut: '2026-10-05' })?.fin).toEqual({ min: '2027-04-03', max: '2027-10-04' });
      expect(bornesAnnee({ ...saisie, libelle: '2026-2028' })).toBeNull();
    });

    it('une campagne s’arrête avec son année', () => {
      expect(bornesCampagne({ dateDebut: '2026-10-05', dateFin: '2027-06-30' })).toEqual({ min: '2026-01-05', max: '2027-06-30' });
      expect(decaler('2027-11-30', { mois: -9 })).toBe('2027-02-28');
    });
  });

  it('une année sans calendrier complet ne s’ouvre pas', () => {
    const detail: AnneeDetailDto = {
      annee: { id: 'a1', libelle: '2026-2027', dateDebut: '2026-10-01', dateFin: '2027-08-31', etat: 'PREPARATION', courante: false },
      calendriers: [{ formationId: null, formationIntitule: null, periodes: [] }],
      manques: ['Calendrier commun : dates du semestre 1 à saisir.'], avertissements: [],
    };
    TestBed.configureTestingModule({
      imports: [AnneeDetailComponent],
      providers: [
        ...providersDeTest, route({ id: 'a1' }), finances,
        { provide: UniversiteService, useValue: { formations: () => of([]) } },
        { provide: ScolariteService, useValue: { annee: () => of(detail), annees: () => of([]), tarifs: () => of([]), estDirection: true, personnel: true, peut: () => true } },
      ],
    });
    const fixture = TestBed.createComponent(AnneeDetailComponent);
    fixture.detectChanges();
    expect(bouton(fixture, "Ouvrir l'année")?.disabled).toBeTrue();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('dates du semestre 1 à saisir');
  });

  describe('nouvelle candidature', () => {
    function creer(doublons: unknown[]) {
      const service = jasmine.createSpyObj('ScolariteService', ['doublons', 'creerCandidature'], { peut: (d: string) => d !== 'ADMISSIONS_DECIDER' });
      service.doublons.and.returnValue(of(doublons));
      service.creerCandidature.and.returnValue(of({ id: 'c1' }));
      TestBed.configureTestingModule({
        imports: [CandidatureComponent],
        providers: [...providersDeTest, route({ campagneId: 'p1' }), { provide: ScolariteService, useValue: service }],
      });
      const fixture = TestBed.createComponent(CandidatureComponent);
      fixture.detectChanges();
      return { page: fixture.componentInstance, service };
    }

    it('ne présélectionne ni le sexe ni le lien du garant', () => {
      const { page } = creer([]);
      expect(page.dossier.sexe).toBeNull();
      expect(page.dossier.garantLien).toBeNull();
    });

    it('avertit d’un doublon et ne crée rien si l’agent renonce', async () => {
      spyOn(Swal, 'fire').and.resolveTo({ isConfirmed: false } as never);
      const { page, service } = creer([{ origine: 'ETUDIANT', reference: '2025-00001', nom: 'Diallo', prenom: 'Awa' }]);
      page.enregistrer();
      await Promise.resolve();
      await Promise.resolve();
      expect(Swal.fire).toHaveBeenCalled();
      expect(service.creerCandidature).not.toHaveBeenCalled();
    });
  });

  describe('inscription', () => {
    function afficher(champs: Partial<InscriptionDto>) {
      const inscription = {
        id: 'i1', matricule: '2026-00001', nom: 'Diallo', prenom: 'Awa', type: 'ADMISSION', statut: 'EN_ATTENTE',
        compte: compte(0), minimum: 20000, statutTarif: 'Normal', avanceAilleurs: 0, echeancierPersonnel: false, echeances: [], remises: [], versements: [], groupes: [], derogationEcheance: null,
        semestres: [{ numero: 1, credits: 36, creditsAttendus: 30, ues: [
          { ueId: 'u1', code: 'UE1', intitule: 'Tronc', credits: 24, obligatoire: true, groupeOption: null, suivie: true, reconnue: false, prerequis: [] },
          { ueId: 'u2', code: 'ANG', intitule: 'Anglais', credits: 6, obligatoire: false, groupeOption: 'Langue', suivie: true, reconnue: false, prerequis: [] },
          { ueId: 'u3', code: 'ARA', intitule: 'Arabe', credits: 6, obligatoire: false, groupeOption: 'Langue', suivie: false, reconnue: false, prerequis: [] },
          { ueId: 'u4', code: 'SPO', intitule: 'Sport', credits: 6, obligatoire: false, groupeOption: 'Libre', suivie: true, reconnue: false, prerequis: [] },
        ] }],
        situation: 'PRESENT', ...champs,
      } as InscriptionDto;
      const service = jasmine.createSpyObj('ScolariteService', ['inscription', 'choisirOptions'], { peut: sansDirection, estDirection: false });
      service.inscription.and.returnValue(of(inscription));
      service.choisirOptions.and.returnValue(of(inscription));
      TestBed.configureTestingModule({
        imports: [InscriptionDetailComponent],
        providers: [...providersDeTest, route({ id: 'i1' }), finances, { provide: ScolariteService, useValue: service }],
      });
      const fixture = TestBed.createComponent(InscriptionDetailComponent);
      fixture.detectChanges();
      return { fixture, service, inscription };
    }

    it('se valide seulement après le versement minimal', () => {
      expect(bouton(afficher({}).fixture, 'Valider')?.disabled).toBeTrue();
      TestBed.resetTestingModule();
      expect(bouton(afficher({ compte: compte(20000) }).fixture, 'Valider')?.disabled).toBeFalse();
    });

    it('un prérequis non acquis ne bloque que si la formation l’exige, et jusqu’à l’autorisation', () => {
      const semestres = [{ numero: 3, credits: 6, creditsAttendus: 6, ues: [
        { ueId: 'u1', code: 'INF301', intitule: 'Structures', credits: 6, obligatoire: true, groupeOption: null, suivie: true, reconnue: false,
          prerequis: [{ code: 'INF201', intitule: 'C', semestre: 2, etat: 'NON_ACQUISE' as const }] },
      ] }];
      const cas = (champs: Partial<InscriptionDto>) => {
        TestBed.resetTestingModule();
        return afficher({ compte: compte(20000), semestres, ...champs }).fixture;
      };
      expect(cas({}).componentInstance.peutValider).toBeTrue();
      const bloquee = cas({ prerequisBloquants: true });
      expect(bouton(bloquee, 'Valider')?.disabled).toBeTrue();
      expect(bloquee.nativeElement.textContent).toContain('Prérequis non acquis : INF201');
      expect(cas({ prerequisBloquants: true, prerequisMotif: 'Vu avec le jury' }).componentInstance.peutValider).toBeTrue();
      semestres[0].ues[0].prerequis[0].etat = 'INCONNUE' as never;
      expect(cas({ prerequisBloquants: true }).componentInstance.peutValider).toBeTrue();
    });

    it('une dérogation échue ne suffit pas', () => {
      expect(afficher({ derogationEcheance: '2020-01-01' }).fixture.componentInstance.peutValider).toBeFalse();
      TestBed.resetTestingModule();
      expect(afficher({ derogationEcheance: '2999-01-01' }).fixture.componentInstance.peutValider).toBeTrue();
    });

    it('choisir une option remplace celle du même groupe et garde les autres', () => {
      const { fixture, service, inscription } = afficher({});
      fixture.componentInstance.choisirOption(inscription, 1, inscription.semestres[0].ues[2]);
      expect(service.choisirOptions).toHaveBeenCalledWith('i1', ['u4', 'u3']);
    });
  });

  describe('import d’un classeur', () => {
    function creer(rapport: Partial<RapportImportDto>) {
      const service = jasmine.createSpyObj('ScolariteService', ['importer', 'imports'], { peut: sansDirection });
      service.imports.and.returnValue(of([]));
      service.importer.and.returnValue(of({ importId: null, acceptees: 0, rejetees: 0, lignes: [], ...rapport }));
      TestBed.configureTestingModule({ imports: [ImportClasseurComponent], providers: [...providersDeTest, { provide: ScolariteService, useValue: service }] });
      const fixture = TestBed.createComponent(ImportClasseurComponent);
      fixture.componentRef.setInput('cible', { type: 'candidats', campagne: 'p1' });
      fixture.detectChanges();
      const fichier = new File(['x'], 'liste.xlsx');
      fixture.componentInstance.choisir({ files: [fichier], value: '' } as unknown as HTMLInputElement);
      fixture.detectChanges();
      return { fixture, service, fichier };
    }

    it('contrôle d’abord, montre les rejets et n’importe qu’après accord', () => {
      const { fixture, service, fichier } = creer({ acceptees: 2, rejetees: 1, lignes: [{ numero: 4, libelle: 'Awa Diallo', motif: 'date fausse' }] });
      expect(service.importer.calls.allArgs()).toEqual([[jasmine.anything(), fichier, false]]);
      expect((fixture.nativeElement as HTMLElement).textContent).toContain('date fausse');
      bouton(fixture, 'Importer 2 ligne(s)')?.click();
      expect(service.importer.calls.mostRecent().args[2]).toBeTrue();
    });

    it('ne propose rien à importer si toutes les lignes sont rejetées', () => {
      expect(bouton(creer({ rejetees: 3 }).fixture, 'Importer 0 ligne(s)')).toBeUndefined();
    });
  });

  it('un dossier en ligne envoyé ne laisse remplacer que les pièces rejetées', () => {
    TestBed.configureTestingModule({ imports: [CandidatureEnLigneComponent], providers: [...providersDeTest, route({ universite: 'u' })] });
    const page = TestBed.createComponent(CandidatureEnLigneComponent).componentInstance;
    const piece = (etat: PieceDeposeeDto['etat']) => ({ etat }) as PieceDeposeeDto;
    page.suivi = { statut: 'BROUILLON' } as DossierEnLigneDto;
    expect(page.peutDeposer(piece('DEPOSEE'))).toBeTrue();
    page.suivi = { statut: 'SOUMISE' } as DossierEnLigneDto;
    expect(page.peutDeposer(piece('DEPOSEE'))).toBeFalse();
    expect(page.peutDeposer(piece('REJETEE'))).toBeTrue();
    page.suivi = { statut: 'REFUSEE' } as DossierEnLigneDto;
    expect(page.peutDeposer(piece('REJETEE'))).toBeFalse();
  });

  it('une carte sans photo ne se choisit pas, et un QR code local est signalé', fakeAsync(() => {
    const carte = (champs: Partial<CarteDto>) => ({ nom: 'Diallo', prenom: 'Awa', matricule: 'M1', formationId: 'f', suivi: 'A_IMPRIMER', photo: true, ...champs }) as CarteDto;
    const cartes = [carte({ inscriptionId: '1' }), carte({ inscriptionId: '2', nom: 'Sow', photo: false })];
    const lire = jasmine.createSpy().and.returnValue(of({ adresse: 'http://localhost:4200/#/carte/', photoExigee: true, formations: { f: 'Info' }, total: 2, cartes }));
    const service = { peut: () => true, annees: () => of([]), cartes: lire };
    TestBed.configureTestingModule({ imports: [CartesComponent], providers: [...providersDeTest, { provide: ScolariteService, useValue: service }] });
    const page = TestBed.createComponent(CartesComponent).componentInstance;
    page.changerAnnee({ id: 'a', etat: 'OUVERTE', dateFin: '2999-08-31' } as AnneeDto);
    tick(300);
    expect(page.adresseLocale).toBeTrue();
    page.basculerToutes();
    page.aller(1);
    expect([...page.choisies.values()]).toEqual([cartes[0]]);
    page.suivi = 'TOUTES_A_FAIRE';
    page.filtrer();
    tick(300);
    expect(page.choisies.size).toBe(0);
    expect(lire.calls.mostRecent().args[1]).toEqual({ recherche: '', formation: '', suivi: ['A_IMPRIMER', 'A_REIMPRIMER', 'PERDUE'], page: 0 });
    page.changerAnnee({ id: 'a', etat: 'OUVERTE', dateFin: '2020-08-31' } as AnneeDto);
    expect(page.selectionnable(cartes[0])).toBeFalse();
    tick(300);
  }));

  it('un départ ne propose ni motif par défaut, ni exclusion à la scolarité', () => {
    const etudiant = { eleveId: 'e', nom: 'Diallo', prenom: 'Awa', matricule: 'M1', situation: 'PRESENT', dateMin: '2026-10-05' } as EtudiantTrouveDto;
    const service = { peut: sansDirection, estDirection: false, departs: () => of([]), chercherEtudiant: () => of(etudiant) };
    const acces = { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap({ matricule: 'M1' }) } } };
    TestBed.configureTestingModule({ imports: [DepartsComponent], providers: [...providersDeTest, acces, { provide: ScolariteService, useValue: service }] });
    const fixture = TestBed.createComponent(DepartsComponent);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    expect(page.saisie).toEqual(jasmine.objectContaining({ type: null, motif: null, dateEffet: '' }));
    expect(page.motifsPossibles).toEqual(['DIPLOME', 'ABANDON', 'TRANSFERT', 'DECES']);
    expect(page.aDecider({ dateRetour: null, retourPrevu: '2020-01-01' } as DepartDto)).toBeTrue();
    expect(page.aDecider({ dateRetour: '2020-01-02', retourPrevu: '2020-01-01' } as DepartDto)).toBeFalse();
  });

  describe('réinscriptions en ligne', () => {
    const attendu = (champs: Partial<AttenduDto>) => ({ eleveId: 'e', formationId: 'f', nom: 'Diallo', prenom: 'Awa', matricule: 'M1', reinscriptionId: null,
      codeRemis: false, confirmee: false, inscriptionId: null, limite: '2999-01-01', ...champs }) as AttenduDto;

    it('une inscription annulée ou un délai dépassé se voient', () => {
      expect(etatReinscription(attendu({}))).toBe('A_DECIDER');
      expect(etatReinscription(attendu({ reinscriptionId: 'r' }))).toBe('CODE_A_REMETTRE');
      expect(etatReinscription(attendu({ reinscriptionId: 'r', codeRemis: true }))).toBe('ATTENDUE');
      expect(etatReinscription(attendu({ reinscriptionId: 'r', codeRemis: true, limite: '2020-01-01' }))).toBe('DEPASSEE');
      expect(etatReinscription(attendu({ reinscriptionId: 'r', confirmee: true, inscriptionId: 'i' }))).toBe('CONFIRMEE');
      expect(etatReinscription(attendu({ reinscriptionId: 'r', confirmee: true }))).toBe('A_DECIDER');
      expect(etatReinscription(attendu({ inscriptionId: 'i' }))).toBe('INSCRIT');
    });

    it('la sélection ignore les inscrits et se vide quand le filtre change', () => {
      const liste = [attendu({}), attendu({ eleveId: 'e2', nom: 'Sow', inscriptionId: 'i' })];
      const service = { peut: () => true, annees: () => of([]), adressePublique: () => of({ identifiant: 'u' }), attendus: () => of(liste) };
      TestBed.configureTestingModule({ imports: [ReinscriptionsComponent], providers: [...providersDeTest, { provide: ScolariteService, useValue: service }] });
      const page = TestBed.createComponent(ReinscriptionsComponent).componentInstance;
      page.changerAnnee({ id: 'a', etat: 'OUVERTE', dateDebut: '2026-10-01', dateFin: '2027-08-31' } as AnneeDto);
      page.basculerTous();
      expect([...page.choisis]).toEqual([liste[0]]);
      page.filtrer();
      expect(page.choisis.size).toBe(0);
    });
  });
});
