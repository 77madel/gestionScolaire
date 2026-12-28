import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of } from 'rxjs';
import { providersDeTest } from '../../../testing/providers-de-test';
import { Droit } from '../droits/droits.model';
import { ScolariteService } from '../scolarite.service';
import { ArchivesComponent } from './archives.component';
import { DossierComponent } from './dossier.component';
import { DossierCompareDto, DossierDto, PieceDossierDto, etiquetteDossier, ordreConseille } from './dossiers.model';
import { DossiersService } from './dossiers.service';
import { PiecesDossierComponent } from './pieces-dossier.component';
import { SanctionsDossierComponent } from './sanctions-dossier.component';

const DOSSIER: DossierDto = {
  id: 'e1', matricule: 'M1', situation: 'PRESENT', archiveLe: null, photo: false,
  identite: { nom: 'Diarra', prenom: 'Awa', dateNaissance: '2004-05-06', lieuNaissance: null, sexe: 'F', nationalite: null, adresse: null, telephone: null, email: null },
  compte: null, garants: [], parcours: [], inscriptions: [], departs: null, anciensMatricules: [], pieceIdentite: true,
};

const piece = (champs: Partial<PieceDossierDto>): PieceDossierDto => ({
  id: 'p1', libelle: "Carte d'identité", nomFichier: 'cni.pdf', valableJusquAu: null, etat: 'SANS_FIN', deposeeLe: '2026-10-01T10:00:00', deposeePar: null, candidature: false, ...champs,
});

function ouvrir(dossier: DossierDto, droits: Droit[], partie: string | null = null, service: object = {}) {
  TestBed.configureTestingModule({
    imports: [DossierComponent],
    providers: [
      ...providersDeTest,
      { provide: DossiersService, useValue: { dossier: () => of(dossier), sanctions: () => of([]), ...service } },
      { provide: ScolariteService, useValue: { peut: (d: Droit) => droits.includes(d) } },
      { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: 'e1' }), queryParamMap: convertToParamMap(partie ? { partie } : {}) } } },
    ],
  });
  const fixture = TestBed.createComponent(DossierComponent);
  fixture.detectChanges();
  fixture.detectChanges();
  return fixture;
}

describe("Dossier de l'étudiant", () => {
  it('ne montre que les parties ouvertes au compte', () => {
    const composant = ouvrir(DOSSIER, ['FINANCES_VOIR'], 'sanctions').componentInstance;
    expect(composant.onglets.map((o) => o.code)).toEqual(['identite', 'etudes', 'paiements']);
    expect(composant.onglet).toBe('identite');
    expect(composant.modifiable).toBeFalse();
  });

  it('un dossier archivé ne se change plus', () => {
    const fixture = ouvrir({ ...DOSSIER, archiveLe: '2026-12-01T08:00:00' }, ['ETUDIANTS_MODIFIER', 'SANCTIONS_GERER'], 'sanctions');
    expect(fixture.componentInstance.modifiable).toBeFalse();
    expect(fixture.nativeElement.textContent).toContain('archivé depuis le 01/12/2026');
    expect(fixture.nativeElement.textContent).not.toContain('Ajouter une sanction');
  });

  it("ne propose comme preuve que les pièces du dossier encore en cours", () => {
    const pieces = [piece({}), piece({ id: 'p2', etat: 'REMPLACEE' }), piece({ id: 'p3', candidature: true })];
    const composant = ouvrir(DOSSIER, ['ETUDIANTS_MODIFIER'], null, { pieces: () => of(pieces) }).componentInstance;
    composant.modifierIdentite();
    expect(composant.preuves.map((p) => p.id)).toEqual(['p1']);
    expect(composant.identite).toEqual(jasmine.objectContaining({ nom: 'Diarra', motif: '', pieceId: null }));
  });

  it("annonce qu'une pièce du même nom est remplacée", () => {
    TestBed.configureTestingModule({ imports: [PiecesDossierComponent], providers: [...providersDeTest, { provide: DossiersService, useValue: { pieces: () => of([piece({})]) } }] });
    const composant = TestBed.createComponent(PiecesDossierComponent).componentInstance;
    composant.eleveId = 'e1';
    composant.ngOnInit();
    composant.libelle = " carte d'IDENTITÉ ";
    expect(composant.remplace).toBeTrue();
    composant.libelle = 'Passeport';
    expect(composant.remplace).toBeFalse();
  });

  it('sans étudiant, les sanctions se lisent mais ne se saisissent pas', () => {
    const sanctions = jasmine.createSpy().and.returnValue(of([]));
    TestBed.configureTestingModule({ imports: [SanctionsDossierComponent], providers: [...providersDeTest, { provide: DossiersService, useValue: { sanctions } }] });
    const fixture = TestBed.createComponent(SanctionsDossierComponent);
    fixture.detectChanges();
    expect(sanctions).toHaveBeenCalledOnceWith(null);
    expect(fixture.nativeElement.querySelector('.btn-pill--plein')).toBeNull();
  });

  it('conseille de garder le dossier qui a le plus servi', () => {
    const d = (matricule: string, inscriptions: string[], verse: number) => ({ matricule, inscriptions, verse }) as DossierCompareDto;
    const garde = (premier: DossierCompareDto, second: DossierCompareDto) => ordreConseille({ premier, second, raisons: [] })[0].matricule;
    expect(garde(d('A', [], 500), d('B', ['L1'], 0))).toBe('B');
    expect(garde(d('A', ['L1'], 0), d('B', ['L1'], 500))).toBe('B');
    expect(garde(d('B', [], 0), d('A', [], 0))).toBe('A');
    expect(etiquetteDossier({ situation: 'SORTI', archive: true }).libelle).toBe('Archivé');
  });

  it("n'archive que les dossiers choisis", () => {
    const echu = (eleveId: string) => ({ eleveId, matricule: eleveId, nom: 'Sow', prenom: 'Issa', situation: 'SORTI' as const, derniereActivite: '2010-06-30' });
    TestBed.configureTestingModule({
      imports: [ArchivesComponent],
      providers: [...providersDeTest, { provide: DossiersService, useValue: { archives: () => of({ conservationAnnees: 10, echus: [echu('a'), echu('b')], archives: [] }) } }],
    });
    const fixture = TestBed.createComponent(ArchivesComponent);
    fixture.detectChanges();
    const composant = fixture.componentInstance;
    expect(composant.tous).toBeFalse();
    composant.basculer('a');
    expect(composant.tous).toBeFalse();
    composant.toutBasculer();
    expect([...composant.choix]).toEqual(['a', 'b']);
    composant.toutBasculer();
    expect(composant.choix.size).toBe(0);
  });
});
