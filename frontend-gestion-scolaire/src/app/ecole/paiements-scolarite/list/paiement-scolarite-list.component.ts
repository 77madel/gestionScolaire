import { Component, OnInit } from '@angular/core';
import { Observable, forkJoin, of } from 'rxjs';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireDto,
  AnneeScolaireService,
  AuthService,
  ClasseDto,
  ClasseService,
  DepenseService,
  DroitsEcoleService,
  EleveDto,
  EleveService,
  NiveauDto,
  NiveauService,
  PaiementScolariteDto,
  PaiementScolariteService,
  Role,
  SituationPaiementDto,
  SituationPaiementEleveDto,
  StatistiqueDepenseDto,
  StatistiqueFinanciereDto,
  StatutPaiement,
  TypePaiement,
} from '@core';
import Swal from 'sweetalert2';
import { PaiementScolariteParametrageComponent } from '../parametrage/paiement-scolarite-parametrage.component';

@Component({
  selector: 'app-paiement-scolarite-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule, PaiementScolariteParametrageComponent],
  templateUrl: './paiement-scolarite-list.component.html',
  styleUrls: ['./paiement-scolarite-list.component.scss'],
})
export class PaiementScolariteListComponent implements OnInit {
  readonly TypePaiement = TypePaiement;
  readonly StatutPaiement = StatutPaiement;

  ongletActif: 'paiements' | 'ensemble' | 'statistiques' | 'parametrage' = 'paiements';

  situation: SituationPaiementDto | null = null;

  // --- Vue d'ensemble (tous les élèves d'une classe) ---
  niveauxEnsemble: NiveauDto[] = [];
  classesEnsemble: ClasseDto[] = [];
  niveauFiltreEnsemble = '';
  classeFiltreEnsemble = '';
  situationsClasse: SituationPaiementEleveDto[] = [];
  chargementEnsemble = false;
  erreurEnsemble = '';

  // --- Alertes de paiement (toutes classes confondues) ---
  alertes: SituationPaiementEleveDto[] = [];
  chargementAlertes = false;

  // --- Statistiques financières (chiffre d'affaires, recouvrement, comparaison années précédentes) ---
  statistiques: StatistiqueFinanciereDto | null = null;
  statistiquesDepenses: StatistiqueDepenseDto | null = null;
  chargementStatistiques = false;
  erreurStatistiques = '';

  peutEcrire = false;
  voitEnsemble = false;
  fixeTarifs = false;
  /** La direction accepte ou refuse les annulations. */
  direction = false;

  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;

  annees: AnneeScolaireDto[] = [];
  anneeScolaireId = '';

  paiements: PaiementScolariteDto[] = [];
  chargement = false;
  erreur = '';

  nouveauType: TypePaiement = TypePaiement.FRAIS_INSCRIPTION;
  nouveauMontant: number | null = null;
  readonly aujourdHui = new Date().toISOString().substring(0, 10);
  nouvelleDatePaiement = new Date().toISOString().substring(0, 10);
  nouveauStatut: StatutPaiement = StatutPaiement.PAYE;
  enregistrementEnCours = false;

  constructor(
    private eleveService: EleveService,
    private anneeScolaireService: AnneeScolaireService,
    private niveauService: NiveauService,
    private classeService: ClasseService,
    private paiementScolariteService: PaiementScolariteService,
    private depenseService: DepenseService,
    private authService: AuthService,
    private droits: DroitsEcoleService,
    private route: ActivatedRoute
  ) {}

  ngOnInit(): void {
    const role = this.authService.sessionValue?.role;
    this.direction = role === Role.ADMINISTRATEUR;
    this.peutEcrire = this.droits.peut('PAIEMENTS_ENCAISSER');
    this.voitEnsemble = this.droits.peut('PAIEMENTS_ENSEMBLE');
    this.fixeTarifs = this.droits.peut('TARIFS_GERER');
    const demande = this.route.snapshot.queryParamMap.get('onglet');
    if (this.voitEnsemble && (demande === 'ensemble' || !this.peutEcrire)) this.ongletActif = 'ensemble';
    else if (this.fixeTarifs && !this.peutEcrire) this.ongletActif = 'parametrage';

    this.anneeScolaireService.findAll().subscribe({
      next: (annees) => (this.annees = annees),
    });
    this.niveauService.findAll().subscribe({ next: (niveaux) => (this.niveauxEnsemble = niveaux) });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireId = annee.id;
        if (this.eleveSelectionne) this.charger();
        this.classeService.findByAnneeScolaire(annee.id, { size: 200 }).subscribe({
          next: (page) => (this.classesEnsemble = page.content),
        });
        this.chargerAlertes();
      },
    });
  }

  /** Élèves en retard de paiement ou pas encore soldés, toutes classes confondues - cf. signalement "avoir des alertes". */
  chargerAlertes(): void {
    if (!this.anneeScolaireId || !this.voitEnsemble) return;
    this.chargementAlertes = true;
    this.paiementScolariteService.alertes(this.anneeScolaireId).subscribe({
      next: (alertes) => {
        this.alertes = alertes;
        this.chargementAlertes = false;
      },
      error: () => (this.chargementAlertes = false),
    });
  }

  get classesPourFiltreEnsemble(): ClasseDto[] {
    return this.niveauFiltreEnsemble
      ? this.classesEnsemble.filter((c) => c.niveauId === this.niveauFiltreEnsemble)
      : this.classesEnsemble;
  }

  changerNiveauFiltreEnsemble(): void {
    if (this.classeFiltreEnsemble && !this.classesPourFiltreEnsemble.some((c) => c.id === this.classeFiltreEnsemble)) {
      this.classeFiltreEnsemble = '';
      this.situationsClasse = [];
    }
  }

  chargerEnsemble(): void {
    if (!this.classeFiltreEnsemble || !this.anneeScolaireId) return;
    this.chargementEnsemble = true;
    this.erreurEnsemble = '';
    this.paiementScolariteService.situationParClasse(this.classeFiltreEnsemble, this.anneeScolaireId).subscribe({
      next: (situations) => {
        this.situationsClasse = situations;
        this.chargementEnsemble = false;
      },
      error: () => {
        this.erreurEnsemble = 'Impossible de charger la situation de paiement de cette classe.';
        this.chargementEnsemble = false;
      },
    });
  }

  get total(): number {
    return this.paiements.filter((p) => !p.annuleLe).reduce((somme, p) => somme + p.montant, 0);
  }

  initiales(eleve: EleveDto): string {
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  rechercherEleve(): void {
    if (!this.rechercheEleve.trim()) {
      this.resultatsEleves = [];
      return;
    }
    this.rechercheEnCours = true;
    this.eleveService.findAll({ q: this.rechercheEleve, size: 10 }).subscribe({
      next: (page) => {
        this.resultatsEleves = page.content;
        this.rechercheEnCours = false;
      },
      error: () => (this.rechercheEnCours = false),
    });
  }

  selectionnerEleve(eleve: EleveDto): void {
    this.eleveSelectionne = eleve;
    this.resultatsEleves = [];
    this.rechercheEleve = '';
    if (this.anneeScolaireId) this.charger();
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
    this.paiements = [];
    this.situation = null;
    this.erreur = '';
  }

  changerAnnee(): void {
    if (this.eleveSelectionne) this.charger();
  }

  charger(): void {
    if (!this.eleveSelectionne || !this.anneeScolaireId) return;
    this.chargement = true;
    this.erreur = '';
    this.paiementScolariteService.findByEleveEtAnnee(this.eleveSelectionne.id, this.anneeScolaireId).subscribe({
      next: (paiements) => {
        this.paiements = paiements;
        this.chargement = false;
      },
      error: () => {
        this.erreur = "Impossible de charger les paiements.";
        this.chargement = false;
      },
    });
    this.chargerSituation();
  }

  /** Relie les différents types de paiement entre eux (montant dû/payé/reste) et signale un éventuel retard. */
  private chargerSituation(): void {
    if (!this.eleveSelectionne || !this.anneeScolaireId) return;
    this.paiementScolariteService.situation(this.eleveSelectionne.id, this.anneeScolaireId).subscribe({
      next: (situation) => {
        this.situation = situation;
        this.proposerReliquat();
      },
      error: () => (this.situation = null),
    });
  }

  verOnglet(onglet: 'paiements' | 'ensemble' | 'statistiques' | 'parametrage'): void {
    this.ongletActif = onglet;
    if (onglet === 'statistiques' && !this.statistiques) this.chargerStatistiques();
  }

  /** Chiffre d'affaires, recouvrement, dépenses et comparaison avec les années précédentes - cf. signalement "pas de statistiques financières". */
  chargerStatistiques(): void {
    if (!this.anneeScolaireId) return;
    this.chargementStatistiques = true;
    this.erreurStatistiques = '';
    forkJoin({
      statistiques: this.paiementScolariteService.statistiques(this.anneeScolaireId),
      statistiquesDepenses: this.droits.peut('DEPENSES') ? this.depenseService.statistiques(this.anneeScolaireId) : of(null),
    }).subscribe({
      next: ({ statistiques, statistiquesDepenses }) => {
        this.statistiques = statistiques;
        this.statistiquesDepenses = statistiquesDepenses;
        this.chargementStatistiques = false;
      },
      error: () => {
        this.erreurStatistiques = 'Impossible de charger les statistiques financières.';
        this.chargementStatistiques = false;
      },
    });
  }


  libelleType(type: TypePaiement): string {
    switch (type) {
      case TypePaiement.FRAIS_INSCRIPTION: return "Frais d'inscription";
      case TypePaiement.TRANCHE_SCOLARITE: return 'Tranche de scolarité';
      default: return type;
    }
  }

  libelleStatut(statut: StatutPaiement): string {
    switch (statut) {
      case StatutPaiement.PAYE: return 'Payé';
      case StatutPaiement.IMPAYE: return 'Impayé';
      case StatutPaiement.PARTIEL: return 'Partiel';
      default: return statut;
    }
  }

  /**
   * Ce qui reste dû pour le type choisi (frais d'inscription ou scolarité), d'après la situation de
   * l'élève. null quand le montant dû est inconnu (situation pas encore chargée ou aucune grille
   * tarifaire) : aucun plafond n'est alors appliqué, comme côté serveur.
   */
  get reliquatType(): number | null {
    const s = this.situation;
    if (!s || s.grilleTarifaireAbsente) return null;
    const reste = this.nouveauType === TypePaiement.FRAIS_INSCRIPTION
      ? s.montantDuInscription - s.montantPayeInscription
      : s.montantDuScolarite - s.montantPayeScolarite;
    return Math.max(0, reste);
  }

  /** Le type choisi est déjà entièrement payé : plus aucune facture ne peut être enregistrée pour lui. */
  get typeSolde(): boolean {
    return this.reliquatType === 0;
  }

  get montantDepasseReliquat(): boolean {
    const reliquat = this.reliquatType;
    return reliquat !== null && !!this.nouveauMontant && this.nouveauMontant > reliquat;
  }

  /** Propose le reliquat restant comme montant, au choix du type et au chargement de la situation de l'élève. */
  proposerReliquat(): void {
    const reliquat = this.reliquatType;
    this.nouveauMontant = reliquat !== null && reliquat > 0 ? reliquat : null;
  }

  get montantInvalide(): boolean {
    return !this.nouveauMontant || this.nouveauMontant <= 0 || this.typeSolde || this.montantDepasseReliquat;
  }

  get dateInvalide(): boolean {
    return this.nouvelleDatePaiement > this.aujourdHui;
  }

  enregistrer(): void {
    const montant = this.nouveauMontant;
    if (!this.eleveSelectionne || !this.anneeScolaireId || !montant || this.montantInvalide || this.dateInvalide) return;
    this.enregistrementEnCours = true;
    this.paiementScolariteService
      .enregistrer({
        eleveId: this.eleveSelectionne.id,
        anneeScolaireId: this.anneeScolaireId,
        type: this.nouveauType,
        montant,
        datePaiement: this.nouvelleDatePaiement,
        statut: this.nouveauStatut,
      })
      .subscribe({
        next: () => {
          this.enregistrementEnCours = false;
          this.nouveauMontant = null;
          Swal.fire({ icon: 'success', title: 'Paiement enregistré' });
          this.charger();
        },
        error: (err) => {
          this.enregistrementEnCours = false;
          // Le serveur a pu refuser un montant au-delà du reliquat : recharger la situation à jour.
          this.chargerSituation();
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'enregistrement du paiement a échoué." });
        },
      });
  }

  telechargerRecu(paiement: PaiementScolariteDto): void {
    const nomFichier = `recu-${paiement.numeroRecu || paiement.id}.pdf`;
    this.paiementScolariteService.telechargerRecu(paiement.id, nomFichier);
  }

  demanderAnnulation(paiement: PaiementScolariteDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Annuler le reçu ${paiement.numeroRecu ?? ''} ?`,
      text: "Le reçu garde son numéro. Le montant sera de nouveau dû quand une autre personne de la direction aura accepté.",
      input: 'text',
      inputLabel: 'Motif',
      inputAttributes: { maxlength: '300' },
      inputValidator: (motif) => (motif.trim() ? null : 'Indiquez le motif.'),
      showCancelButton: true,
      confirmButtonText: "Demander l'annulation",
      cancelButtonText: 'Fermer',
    }).then((r) => {
      if (r.isConfirmed) this.suivre(this.paiementScolariteService.demanderAnnulation(paiement.id, r.value));
    });
  }

  repondreAnnulation(paiement: PaiementScolariteDto): void {
    Swal.fire({
      icon: 'question',
      title: `Annulation du reçu ${paiement.numeroRecu ?? ''}`,
      text: `Motif : ${paiement.annulationMotif}`,
      showCancelButton: true,
      showDenyButton: true,
      confirmButtonText: "Accepter l'annulation",
      denyButtonText: 'Refuser',
      cancelButtonText: 'Fermer',
    }).then((r) => {
      if (r.isConfirmed || r.isDenied) this.suivre(this.paiementScolariteService.repondreAnnulation(paiement.id, r.isConfirmed ? 'accepter' : 'refuser'));
    });
  }

  private suivre(appel: Observable<PaiementScolariteDto>): void {
    appel.subscribe({
      next: () => this.charger(),
      error: (e: Error) => Swal.fire({ icon: 'error', title: 'Annulation', text: e.message }),
    });
  }
}
