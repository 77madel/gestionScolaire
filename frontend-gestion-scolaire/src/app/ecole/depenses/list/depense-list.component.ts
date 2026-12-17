import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { forkJoin } from 'rxjs';
import {
  AnneeScolaireDto,
  AnneeScolaireService,
  AuthService,
  CategorieDepense,
  DepenseDto,
  DepenseService,
  Role,
  StatistiqueDepenseDto,
} from '@core';
import Swal from 'sweetalert2';

/**
 * Suivi des dépenses de l'établissement (salaires, factures, fournitures, entretien...) - cf.
 * signalement "pas de partie dédiée aux dépenses, seulement les paiements reçus des élèves".
 */
@Component({
  selector: 'app-depense-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './depense-list.component.html',
  styleUrls: ['./depense-list.component.scss'],
})
export class DepenseListComponent implements OnInit {
  readonly CategorieDepense = CategorieDepense;

  peutEcrire = false;

  annees: AnneeScolaireDto[] = [];
  anneeScolaireId = '';

  depenses: DepenseDto[] = [];
  statistiques: StatistiqueDepenseDto | null = null;
  chargement = false;
  erreur = '';

  // --- Formulaire d'ajout/modification ---
  depenseEnEdition: DepenseDto | null = null;
  nouvelleCategorie: CategorieDepense = CategorieDepense.FACTURE;
  nouveauLibelle = '';
  nouveauMontant: number | null = null;
  readonly aujourdHui = new Date().toISOString().substring(0, 10);
  nouvelleDate = new Date().toISOString().substring(0, 10);
  nouveauBeneficiaire = '';
  fichierSelectionne: File | null = null;
  enregistrementEnCours = false;

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private depenseService: DepenseService,
    private authService: AuthService,
  ) {}

  ngOnInit(): void {
    const role = this.authService.sessionValue?.role;
    this.peutEcrire = role === Role.ADMINISTRATEUR || role === Role.SECRETARIAT;

    this.anneeScolaireService.findAll().subscribe({ next: (annees) => (this.annees = annees) });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireId = annee.id;
        this.charger();
      },
      error: () => {
        this.erreur = "Impossible de charger l'année scolaire active.";
      },
    });
  }

  changerAnnee(): void {
    if (this.anneeScolaireId) this.charger();
  }

  charger(): void {
    this.chargement = true;
    this.erreur = '';
    forkJoin({
      depenses: this.depenseService.findByAnneeScolaire(this.anneeScolaireId),
      statistiques: this.depenseService.statistiques(this.anneeScolaireId),
    }).subscribe({
      next: ({ depenses, statistiques }) => {
        this.depenses = depenses;
        this.statistiques = statistiques;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger les dépenses.';
        this.chargement = false;
      },
    });
  }

  libelleCategorie(categorie: CategorieDepense): string {
    switch (categorie) {
      case CategorieDepense.SALAIRE: return 'Salaire';
      case CategorieDepense.FACTURE: return 'Facture';
      case CategorieDepense.FOURNITURE: return 'Fourniture';
      case CategorieDepense.ENTRETIEN: return 'Entretien';
      case CategorieDepense.AUTRE: return 'Autre';
      default: return categorie;
    }
  }

  totalCategorie(categorie: CategorieDepense): number {
    return this.statistiques?.repartitionParCategorie.find((r) => r.categorie === categorie)?.total ?? 0;
  }

  get montantInvalide(): boolean {
    return !this.nouveauMontant || this.nouveauMontant <= 0;
  }

  get dateInvalide(): boolean {
    return this.nouvelleDate > this.aujourdHui;
  }

  modifier(depense: DepenseDto): void {
    this.depenseEnEdition = depense;
    this.nouvelleCategorie = depense.categorie;
    this.nouveauLibelle = depense.libelle;
    this.nouveauMontant = depense.montant;
    this.nouvelleDate = depense.dateDepense;
    this.nouveauBeneficiaire = depense.beneficiaire || '';
    this.fichierSelectionne = null;
  }

  annulerEdition(): void {
    this.depenseEnEdition = null;
    this.reinitialiserFormulaire();
  }

  private reinitialiserFormulaire(): void {
    this.nouvelleCategorie = CategorieDepense.FACTURE;
    this.nouveauLibelle = '';
    this.nouveauMontant = null;
    this.nouvelleDate = this.aujourdHui;
    this.nouveauBeneficiaire = '';
    this.fichierSelectionne = null;
  }

  onFichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.fichierSelectionne = input.files?.[0] ?? null;
  }

  enregistrer(): void {
    if (!this.anneeScolaireId || !this.nouveauLibelle.trim() || this.montantInvalide || this.dateInvalide) return;
    this.enregistrementEnCours = true;
    const dto = {
      anneeScolaireId: this.anneeScolaireId,
      categorie: this.nouvelleCategorie,
      libelle: this.nouveauLibelle,
      montant: this.nouveauMontant as number,
      dateDepense: this.nouvelleDate,
      beneficiaire: this.nouveauBeneficiaire || null,
    };
    const operation = this.depenseEnEdition
      ? this.depenseService.update(this.depenseEnEdition.id, dto)
      : this.depenseService.create(dto);
    operation.subscribe({
      next: (resultat) => {
        if (this.fichierSelectionne) {
          this.depenseService.uploaderJustificatif(resultat.id, this.fichierSelectionne).subscribe({
            next: () => this.finaliserEnregistrement(),
            error: () => {
              this.finaliserEnregistrement();
              Swal.fire({ icon: 'warning', title: 'Dépense enregistrée', text: "L'envoi du justificatif a échoué, vous pouvez réessayer." });
            },
          });
        } else {
          this.finaliserEnregistrement();
        }
      },
      error: (err) => {
        this.enregistrementEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'enregistrement a échoué." });
      },
    });
  }

  private finaliserEnregistrement(): void {
    this.enregistrementEnCours = false;
    this.depenseEnEdition = null;
    this.reinitialiserFormulaire();
    Swal.fire({ icon: 'success', title: 'Dépense enregistrée', timer: 1500, showConfirmButton: false });
    this.charger();
  }

  voirJustificatif(depense: DepenseDto): void {
    this.depenseService.previsualiserJustificatif(depense.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        window.open(url, '_blank');
        setTimeout(() => window.URL.revokeObjectURL(url), 60000);
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de charger le justificatif.' }),
    });
  }

  supprimer(depense: DepenseDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer cette dépense ?',
      text: `${depense.libelle} — ${depense.montant} FCFA`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.depenseService.delete(depense.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
