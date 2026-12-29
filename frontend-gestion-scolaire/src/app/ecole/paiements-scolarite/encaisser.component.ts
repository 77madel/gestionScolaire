import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, OnChanges, OnInit, Output } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { finalize, forkJoin, of, switchMap } from 'rxjs';
import {
  AnneeScolaireDto, AuthService, DroitsEcoleService, EleveDto, EleveService, EncaissementDto, FORMULAIRE, FRAIS, FraisService, MODES, ModePaiement, PosteDto, RecuDto, Role, SituationPaiementDto,
  TypeFrais, aujourdhui, cles, demanderTexte, executer,
} from '@core';
import { AccordsEleveComponent } from './accords-eleve.component';
import { SituationComponent } from './situation.component';

/** Trouver un élève ou un reçu, voir ce qui est dû, encaisser et remettre le reçu. */
@Component({
  selector: 'app-encaisser',
  imports: [FORMULAIRE, DatePipe, DecimalPipe, FeatherModule, RouterLink, SituationComponent, AccordsEleveComponent],
  templateUrl: './encaisser.component.html',
  styleUrls: ['../_ui-ecole.scss'],
})
export class EncaisserComponent implements OnInit, OnChanges {
  @Input({ required: true }) annee!: AnneeScolaireDto;
  @Output() modifie = new EventEmitter<void>();

  readonly frais = FRAIS;
  readonly modes = MODES;
  readonly listeModes = cles(MODES);
  readonly jour = aujourdhui();
  readonly direction: boolean;
  readonly peutRechercher: boolean;

  recherche = '';
  parRecu = false;
  eleves: EleveDto[] | null = null;
  recusTrouves: RecuDto[] | null = null;
  enRecherche = false;

  eleve: EleveDto | null = null;
  situation: SituationPaiementDto | null = null;
  recus: RecuDto[] = [];
  chargement = false;
  erreur = '';

  /** Un frais, une prise en charge (son id), ou vide : ce qui est dû en premier. */
  objet = '';
  montant: number | null = null;
  mode: ModePaiement = 'ESPECES';
  reference = '';
  date = this.jour;
  enCours = false;
  dernier: RecuDto | null = null;

  constructor(private service: FraisService, private elevesService: EleveService, private route: ActivatedRoute, private router: Router, droits: DroitsEcoleService, auth: AuthService) {
    this.direction = auth.sessionValue?.role === Role.ADMINISTRATEUR;
    this.peutRechercher = droits.peut('ELEVES_LISTE');
  }

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((p) => {
      this.parRecu = p.get('chercher') === 'recu';
      const id = p.get('eleve');
      if (!id) this.eleve = null;
      else if (id !== this.eleve?.id) this.elevesService.findById(id).subscribe({ next: (e) => this.choisir(e), error: (e: Error) => (this.erreur = e.message) });
    });
  }

  ngOnChanges(): void {
    if (this.eleve) this.charger();
  }

  chercher(): void {
    const texte = this.recherche.trim();
    this.enRecherche = true;
    this.erreur = '';
    executer(
      forkJoin({
        eleves: this.parRecu ? of(null) : this.elevesService.findAll({ q: texte, size: 10 }),
        recus: this.parRecu ? this.service.chercherRecu(texte) : of(null),
      }).pipe(finalize(() => (this.enRecherche = false))),
      (r) => {
        this.eleves = r.eleves?.content ?? null;
        this.recusTrouves = r.recus;
      }
    );
  }

  ouvrir(eleve: string | null): void {
    this.eleves = this.recusTrouves = null;
    this.recherche = '';
    this.router.navigate([], { queryParams: { onglet: 'encaisser', ...(eleve ? { eleve } : {}) } });
  }

  private choisir(eleve: EleveDto): void {
    this.eleve = eleve;
    this.dernier = null;
    this.charger();
  }

  charger(): void {
    const eleve = this.eleve as EleveDto;
    this.chargement = true;
    this.erreur = '';
    this.situation = null;
    forkJoin({ situation: this.service.situation(eleve.id, this.annee.id), recus: this.service.recus(eleve.id, this.annee.id) })
      .pipe(finalize(() => (this.chargement = false)))
      .subscribe({
        next: (r) => {
          this.recus = r.recus;
          this.actualiser(r.situation);
        },
        error: (e: Error) => (this.erreur = e.message),
      });
  }

  actualiser(situation: SituationPaiementDto): void {
    this.situation = situation;
    this.objet = situation.grilleTarifaireAbsente ? 'TRANCHE_SCOLARITE' : '';
    this.montant = null;
    this.reference = '';
    this.date = this.jour;
  }

  // --- Encaisser ---

  get postesDus(): PosteDto[] {
    return this.situation?.postes.filter((p) => p.reste > 0) ?? [];
  }

  /** Sans tarif, tous les frais se proposent. */
  get fraisProposes(): TypeFrais[] {
    return this.situation?.grilleTarifaireAbsente ? cles(FRAIS) : this.postesDus.map((p) => p.type);
  }

  get aides() {
    return this.situation?.prisesEnCharge.filter((p) => p.reste > 0) ?? [];
  }

  /** Somme à ne pas dépasser ; null si elle est inconnue. */
  get plafond(): number | null {
    const s = this.situation as SituationPaiementDto;
    const aide = this.aides.find((p) => p.id === this.objet);
    if (aide) return aide.reste;
    if (s.grilleTarifaireAbsente) return null;
    return this.objet ? (this.postesDus.find((p) => p.type === this.objet)?.reste ?? 0) : s.resteAPayer;
  }

  /** Les espèces se datent du jour ; seule la direction reprend d'anciens paiements. */
  get dateFixe(): boolean {
    return this.mode === 'ESPECES' && !this.direction;
  }

  changerMode(): void {
    if (this.dateFixe) this.date = this.jour;
  }

  encaisser(): void {
    const aide = this.aides.find((p) => p.id === this.objet);
    const saisie: EncaissementDto = {
      eleveId: (this.eleve as EleveDto).id, anneeScolaireId: this.annee.id, type: aide || !this.objet ? null : (this.objet as TypeFrais), montant: this.montant, mode: this.mode,
      reference: this.mode === 'ESPECES' ? null : this.reference.trim(), datePaiement: this.date, priseEnChargeId: aide?.id ?? null,
    };
    this.enCours = true;
    executer(this.service.encaisser(saisie).pipe(finalize(() => (this.enCours = false))), (recu) => {
      this.dernier = recu;
      this.charger();
    });
  }

  // --- Reçus ---

  objetDuRecu(r: RecuDto): string {
    return r.parts.map((p) => FRAIS[p.type]).join(' + ');
  }

  compte(r: RecuDto): boolean {
    return !r.annuleLe && r.remboursement !== 'RENDU';
  }

  imprimer(r: RecuDto): void {
    this.service.montrerRecu(r);
  }

  annuler(r: RecuDto): void {
    executer(
      demanderTexte(`Annuler le reçu ${r.numeroRecu ?? ''} ?`, "Demander l'annulation", 300, 'Motif').pipe(switchMap((motif) => this.service.demanderAnnulation(r.id, motif))),
      () => {
        this.charger();
        this.modifie.emit();
      }
    );
  }
}
