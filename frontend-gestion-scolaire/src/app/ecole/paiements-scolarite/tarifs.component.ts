import { DecimalPipe } from '@angular/common';
import { Component, Input, OnChanges, OnInit } from '@angular/core';
import { FeatherModule } from 'angular-feather';
import { finalize, switchMap } from 'rxjs';
import {
  AnneeScolaireDto, ClasseDto, ClasseService, FORMULAIRE, FRAIS, FiliereDto, FiliereService, FraisService, NiveauDto, NiveauService, ReglageFraisDto, TarifDto, TypeFrais, cles, confirmer, executer, somme,
} from '@core';
import { TranchesComponent } from './tranches.component';

/** Frais par niveau, filière ou classe, et ce que l'école choisit pour ses rappels et ses caisses. */
@Component({
  selector: 'app-tarifs',
  imports: [FORMULAIRE, DecimalPipe, FeatherModule, TranchesComponent],
  templateUrl: './tarifs.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class TarifsComponent implements OnInit, OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  readonly frais = FRAIS;
  readonly autres = cles(FRAIS).filter((f): f is TypeFrais => f !== 'FRAIS_INSCRIPTION' && f !== 'TRANCHE_SCOLARITE');
  niveaux: NiveauDto[] = [];
  filieres: FiliereDto[] = [];
  classes: ClasseDto[] = [];
  tarifs: TarifDto[] | null = null;
  edite: TarifDto | null = null;
  portee: 'niveau' | 'filiere' | 'classe' = 'niveau';
  reglages: ReglageFraisDto | null = null;
  regle = false;
  enCours = false;
  erreur = '';

  constructor(private service: FraisService, private niveauxService: NiveauService, private filieresService: FiliereService, private classesService: ClasseService) {}

  ngOnInit(): void {
    this.niveauxService.findAll().subscribe({ next: (n) => (this.niveaux = n), error: (e: Error) => (this.erreur = e.message) });
    this.filieresService.findAll().subscribe({ next: (f) => (this.filieres = f), error: () => undefined });
    this.service.reglages().subscribe({ next: (r) => (this.reglages = r), error: (e: Error) => (this.erreur = e.message) });
  }

  ngOnChanges(): void {
    this.edite = this.tarifs = null;
    this.service.tarifsDeLAnnee(this.annee.id).subscribe({ next: (t) => (this.tarifs = t), error: (e: Error) => (this.erreur = e.message) });
    this.classesService.findByAnneeScolaire(this.annee.id, { size: 200 }).subscribe({ next: (p) => (this.classes = p.content), error: () => undefined });
  }

  nom(t: TarifDto): string {
    return t.classe ? `Classe ${t.classe}` : t.filiere ? `${t.niveau}, ${t.filiere}` : (t.niveau ?? '');
  }

  /** Niveaux ouverts cette année, sans aucun tarif. */
  get manquants(): string[] {
    const ouverts = new Set(this.classes.map((c) => c.niveauId));
    return this.niveaux.filter((n) => ouverts.has(n.id) && !this.tarifs?.some((t) => t.niveauId === n.id)).map((n) => n.libelle);
  }

  total(t: TarifDto): number {
    return (t.montantFraisInscription ?? 0) + (t.montantScolariteAnnuelle ?? 0) + somme(t.annexes.map((a) => a.montant));
  }

  nouveau(): void {
    this.portee = 'niveau';
    this.edite = { niveauId: null, filiereId: null, classeId: null, anneeScolaireId: this.annee.id, montantFraisInscription: null, montantScolariteAnnuelle: null, annexes: [], tranches: [] };
  }

  /** copie : mêmes montants pour un autre niveau ou une classe. */
  ouvrir(t: TarifDto, copie = false): void {
    this.edite = structuredClone(t);
    this.portee = t.classeId ? 'classe' : t.filiereId ? 'filiere' : 'niveau';
    if (copie) this.edite = { ...this.edite, id: undefined, niveauId: null, filiereId: null, classeId: null };
  }

  changerPortee(t: TarifDto): void {
    if (this.portee !== 'classe') t.classeId = null;
    else t.niveauId = null;
    if (this.portee !== 'filiere') t.filiereId = null;
  }

  ajouterFrais(t: TarifDto): void {
    t.annexes.push({ type: this.autres.find((f) => !t.annexes.some((a) => a.type === f)) ?? 'AUTRE', libelle: null, montant: null, dateEcheance: null });
  }

  manque(t: TarifDto): string {
    return t.tranches.length && somme(t.tranches.map((x) => x.montant)) !== (t.montantScolariteAnnuelle ?? 0) ? 'Les tranches doivent faire la scolarité annuelle.' : '';
  }

  enregistrer(t: TarifDto): void {
    this.enCours = true;
    const saisie = { ...t, annexes: t.annexes.map((a) => ({ ...a, dateEcheance: a.dateEcheance || null })) };
    executer(this.service.enregistrerTarif(saisie).pipe(finalize(() => (this.enCours = false))), (tarifs) => {
      this.tarifs = tarifs;
      this.edite = null;
    });
  }

  supprimer(t: TarifDto): void {
    executer(
      confirmer(`Supprimer le tarif de « ${this.nom(t)} » ?`, 'Supprimer', 'Les paiements déjà reçus restent.').pipe(switchMap(() => this.service.supprimerTarif(t.id as string))),
      () => (this.tarifs = this.tarifs?.filter((x) => x.id !== t.id) ?? null)
    );
  }

  regler(): void {
    this.enCours = true;
    this.regle = false;
    executer(this.service.regler(this.reglages as ReglageFraisDto).pipe(finalize(() => (this.enCours = false))), (r) => {
      this.reglages = r;
      this.regle = true;
    });
  }
}
