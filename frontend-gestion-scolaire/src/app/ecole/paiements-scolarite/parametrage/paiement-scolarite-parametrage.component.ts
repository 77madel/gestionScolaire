import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { FeatherModule } from 'angular-feather';
import { forkJoin } from 'rxjs';
import {
  AnneeScolaireDto,
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  EcheanceScolariteDto,
  EcheanceScolariteService,
  GrilleTarifaireDto,
  GrilleTarifaireService,
  NiveauDto,
  NiveauService,
} from '@core';
import Swal from 'sweetalert2';

/** Ligne éditable : tarif existant (ou vide, pas encore configuré) pour un niveau ou une classe. */
interface LigneTarif {
  /** Vide pour la surcharge par classe (le niveau est dérivé de la classe choisie au moment d'enregistrer). */
  niveauId: string;
  niveauLibelle: string;
  grilleId: string | null;
  montantFraisInscription: number;
  montantScolariteAnnuelle: number;
  enregistrement: boolean;
}

/** Ligne éditable d'échéance - nouvelle (id null) ou existante. */
interface LigneEcheance {
  id: string | null;
  libelle: string;
  dateEcheance: string;
  montant: number | null;
  enregistrement: boolean;
}

/**
 * Paramétrage du suivi des paiements : montants attendus par niveau (grille tarifaire) et
 * échéancier des tranches de scolarité (dates limites) - cf. signalement "pas de véritable
 * suivi/contrôle des paiements, pas d'échéances". Une classe précise peut surcharger le tarif et
 * l'échéancier du niveau entier - cf. signalement "les montants ne sont pas forcément les mêmes
 * selon les classes".
 */
@Component({
  selector: 'app-paiement-scolarite-parametrage',
  standalone: true,
  imports: [CommonModule, FormsModule, FeatherModule],
  templateUrl: './paiement-scolarite-parametrage.component.html',
  styleUrls: ['./paiement-scolarite-parametrage.component.scss'],
})
export class PaiementScolariteParametrageComponent implements OnInit {
  annees: AnneeScolaireDto[] = [];
  anneeScolaireId = '';
  niveaux: NiveauDto[] = [];
  classes: ClasseDto[] = [];
  lignes: LigneTarif[] = [];
  chargement = false;
  erreur = '';

  // --- Échéancier (par niveau choisi) ---
  niveauEcheancierId = '';
  echeances: LigneEcheance[] = [];
  chargementEcheances = false;

  // --- Surcharge par classe (tarif + échéancier propres à une classe précise) ---
  classeSurchargeId = '';
  ligneTarifClasse: LigneTarif = { niveauId: '', niveauLibelle: '', grilleId: null, montantFraisInscription: 0, montantScolariteAnnuelle: 0, enregistrement: false };
  echeancesClasse: LigneEcheance[] = [];
  chargementSurchargeClasse = false;

  private toutesGrilles: GrilleTarifaireDto[] = [];
  private toutesEcheances: EcheanceScolariteDto[] = [];

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private niveauService: NiveauService,
    private classeService: ClasseService,
    private grilleTarifaireService: GrilleTarifaireService,
    private echeanceScolariteService: EcheanceScolariteService,
  ) {}

  ngOnInit(): void {
    this.chargement = true;
    forkJoin({
      niveaux: this.niveauService.findAll(),
      annees: this.anneeScolaireService.findAll(),
      anneeActive: this.anneeScolaireService.findActive(),
    }).subscribe({
      next: ({ niveaux, annees, anneeActive }) => {
        this.niveaux = niveaux;
        this.annees = annees;
        this.anneeScolaireId = anneeActive.id;
        this.niveauEcheancierId = niveaux[0]?.id ?? '';
        this.changerAnnee();
      },
      error: () => {
        this.erreur = "Impossible de charger le paramétrage des paiements.";
        this.chargement = false;
      },
    });
  }

  changerAnnee(): void {
    if (!this.anneeScolaireId) return;
    this.classeSurchargeId = '';
    this.classeService.findByAnneeScolaire(this.anneeScolaireId, { size: 200 }).subscribe({
      next: (page) => (this.classes = page.content),
    });
    this.charger();
  }

  libelleClasse(classe: ClasseDto): string {
    const niveau = this.niveaux.find((n) => n.id === classe.niveauId);
    return niveau ? `${classe.nom} (${niveau.libelle})` : classe.nom;
  }

  // ---------- Grille tarifaire + échéancier : chargement commun (une seule requête pour les deux onglets) ----------

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    forkJoin({
      grilles: this.grilleTarifaireService.findByAnneeScolaire(this.anneeScolaireId),
      echeances: this.echeanceScolariteService.findByAnneeScolaire(this.anneeScolaireId),
    }).subscribe({
      next: ({ grilles, echeances }) => {
        this.toutesGrilles = grilles;
        this.toutesEcheances = echeances;
        this.construireLignesNiveau();
        this.construireEcheancesNiveau();
        this.construireSurchargeClasse();
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger la grille tarifaire et l\'échéancier.';
        this.chargement = false;
      },
    });
  }

  private construireLignesNiveau(): void {
    this.lignes = this.niveaux.map((niveau) => {
      const existante = this.toutesGrilles.find((g) => g.niveauId === niveau.id && !g.classeId);
      return {
        niveauId: niveau.id,
        niveauLibelle: niveau.libelle,
        grilleId: existante?.id ?? null,
        montantFraisInscription: existante?.montantFraisInscription ?? 0,
        montantScolariteAnnuelle: existante?.montantScolariteAnnuelle ?? 0,
        enregistrement: false,
      };
    });
  }

  enregistrerLigne(ligne: LigneTarif): void {
    ligne.enregistrement = true;
    const dto: Omit<GrilleTarifaireDto, 'id' | 'niveauLibelle' | 'classeNom'> = {
      niveauId: ligne.niveauId,
      classeId: null,
      anneeScolaireId: this.anneeScolaireId,
      montantFraisInscription: ligne.montantFraisInscription || 0,
      montantScolariteAnnuelle: ligne.montantScolariteAnnuelle || 0,
    };
    const operation = ligne.grilleId
      ? this.grilleTarifaireService.update(ligne.grilleId, dto)
      : this.grilleTarifaireService.create(dto);
    operation.subscribe({
      next: (resultat) => {
        ligne.grilleId = resultat.id;
        ligne.enregistrement = false;
        Swal.fire({ icon: 'success', title: 'Tarif enregistré', timer: 1200, showConfirmButton: false });
      },
      error: (err) => {
        ligne.enregistrement = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'enregistrement a échoué." });
      },
    });
  }

  // ---------- Échéancier du niveau ----------

  changerNiveauEcheancier(): void {
    this.construireEcheancesNiveau();
  }

  private construireEcheancesNiveau(): void {
    if (!this.niveauEcheancierId) return;
    this.echeances = this.toutesEcheances
      .filter((e) => e.niveauId === this.niveauEcheancierId && !e.classeId)
      .sort((a, b) => a.dateEcheance.localeCompare(b.dateEcheance))
      .map((e) => ({ id: e.id, libelle: e.libelle, dateEcheance: e.dateEcheance, montant: e.montant, enregistrement: false }));
  }

  ajouterEcheance(): void {
    this.echeances.push({ id: null, libelle: '', dateEcheance: '', montant: null, enregistrement: false });
  }

  enregistrerEcheance(ligne: LigneEcheance): void {
    this.enregistrerEcheanceGenerique(ligne, this.niveauEcheancierId, null);
  }

  supprimerEcheance(ligne: LigneEcheance): void {
    this.supprimerEcheanceGenerique(ligne, this.echeances, (liste) => (this.echeances = liste));
  }

  // ---------- Surcharge par classe (tarif + échéancier propres à une classe précise) ----------

  changerClasseSurcharge(): void {
    this.construireSurchargeClasse();
  }

  private construireSurchargeClasse(): void {
    if (!this.classeSurchargeId) {
      this.ligneTarifClasse = { niveauId: '', niveauLibelle: '', grilleId: null, montantFraisInscription: 0, montantScolariteAnnuelle: 0, enregistrement: false };
      this.echeancesClasse = [];
      return;
    }
    const existante = this.toutesGrilles.find((g) => g.classeId === this.classeSurchargeId);
    this.ligneTarifClasse = {
      niveauId: '',
      niveauLibelle: '',
      grilleId: existante?.id ?? null,
      montantFraisInscription: existante?.montantFraisInscription ?? 0,
      montantScolariteAnnuelle: existante?.montantScolariteAnnuelle ?? 0,
      enregistrement: false,
    };
    this.echeancesClasse = this.toutesEcheances
      .filter((e) => e.classeId === this.classeSurchargeId)
      .sort((a, b) => a.dateEcheance.localeCompare(b.dateEcheance))
      .map((e) => ({ id: e.id, libelle: e.libelle, dateEcheance: e.dateEcheance, montant: e.montant, enregistrement: false }));
  }

  private classeChoisie(): ClasseDto | undefined {
    return this.classes.find((c) => c.id === this.classeSurchargeId);
  }

  enregistrerTarifClasse(): void {
    const classe = this.classeChoisie();
    if (!classe) return;
    this.ligneTarifClasse.enregistrement = true;
    const dto: Omit<GrilleTarifaireDto, 'id' | 'niveauLibelle' | 'classeNom'> = {
      niveauId: classe.niveauId,
      classeId: classe.id,
      anneeScolaireId: this.anneeScolaireId,
      montantFraisInscription: this.ligneTarifClasse.montantFraisInscription || 0,
      montantScolariteAnnuelle: this.ligneTarifClasse.montantScolariteAnnuelle || 0,
    };
    const operation = this.ligneTarifClasse.grilleId
      ? this.grilleTarifaireService.update(this.ligneTarifClasse.grilleId, dto)
      : this.grilleTarifaireService.create(dto);
    operation.subscribe({
      next: (resultat) => {
        this.ligneTarifClasse.grilleId = resultat.id;
        this.ligneTarifClasse.enregistrement = false;
        Swal.fire({ icon: 'success', title: 'Tarif de la classe enregistré', timer: 1200, showConfirmButton: false });
      },
      error: (err) => {
        this.ligneTarifClasse.enregistrement = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'enregistrement a échoué." });
      },
    });
  }

  supprimerSurchargeTarifClasse(): void {
    if (!this.ligneTarifClasse.grilleId) return;
    const id = this.ligneTarifClasse.grilleId;
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer la surcharge de tarif de cette classe ?',
      text: 'La classe reviendra au tarif par défaut du niveau.',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.grilleTarifaireService.delete(id).subscribe({
        next: () => {
          this.ligneTarifClasse = { niveauId: '', niveauLibelle: '', grilleId: null, montantFraisInscription: 0, montantScolariteAnnuelle: 0, enregistrement: false };
        },
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  ajouterEcheanceClasse(): void {
    this.echeancesClasse.push({ id: null, libelle: '', dateEcheance: '', montant: null, enregistrement: false });
  }

  enregistrerEcheanceClasse(ligne: LigneEcheance): void {
    const classe = this.classeChoisie();
    if (!classe) return;
    this.enregistrerEcheanceGenerique(ligne, classe.niveauId, classe.id);
  }

  supprimerEcheanceClasse(ligne: LigneEcheance): void {
    this.supprimerEcheanceGenerique(ligne, this.echeancesClasse, (liste) => (this.echeancesClasse = liste));
  }

  // ---------- Helpers échéance partagés entre le niveau et la surcharge par classe ----------

  private enregistrerEcheanceGenerique(ligne: LigneEcheance, niveauId: string, classeId: string | null): void {
    if (!ligne.libelle.trim() || !ligne.dateEcheance || ligne.montant === null || ligne.montant < 0) {
      Swal.fire({ icon: 'warning', title: 'Champs incomplets', text: 'Libellé, date et montant sont obligatoires.' });
      return;
    }
    ligne.enregistrement = true;
    const dto: Omit<EcheanceScolariteDto, 'id' | 'niveauLibelle' | 'classeNom'> = {
      niveauId,
      classeId,
      anneeScolaireId: this.anneeScolaireId,
      libelle: ligne.libelle,
      dateEcheance: ligne.dateEcheance,
      montant: ligne.montant,
    };
    const operation = ligne.id
      ? this.echeanceScolariteService.update(ligne.id, dto)
      : this.echeanceScolariteService.create(dto);
    operation.subscribe({
      next: (resultat) => {
        ligne.id = resultat.id;
        ligne.enregistrement = false;
        Swal.fire({ icon: 'success', title: 'Échéance enregistrée', timer: 1200, showConfirmButton: false });
      },
      error: (err) => {
        ligne.enregistrement = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'enregistrement a échoué." });
      },
    });
  }

  private supprimerEcheanceGenerique(ligne: LigneEcheance, liste: LigneEcheance[], appliquer: (liste: LigneEcheance[]) => void): void {
    if (!ligne.id) {
      appliquer(liste.filter((e) => e !== ligne));
      return;
    }
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer cette échéance ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed || !ligne.id) return;
      this.echeanceScolariteService.delete(ligne.id).subscribe({
        next: () => appliquer(liste.filter((e) => e !== ligne)),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
