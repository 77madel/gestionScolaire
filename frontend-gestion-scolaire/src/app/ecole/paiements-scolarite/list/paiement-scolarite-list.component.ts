import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireDto,
  AnneeScolaireService,
  AuthService,
  EleveDto,
  EleveService,
  PaiementScolariteDto,
  PaiementScolariteService,
  Role,
  StatutPaiement,
  TypePaiement,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-paiement-scolarite-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './paiement-scolarite-list.component.html',
  styleUrls: ['./paiement-scolarite-list.component.scss'],
})
export class PaiementScolariteListComponent implements OnInit {
  readonly TypePaiement = TypePaiement;
  readonly StatutPaiement = StatutPaiement;

  peutEcrire = false;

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
  nouvelleDatePaiement = new Date().toISOString().substring(0, 10);
  nouveauStatut: StatutPaiement = StatutPaiement.PAYE;
  nouveauNumeroRecu = '';
  enregistrementEnCours = false;

  constructor(
    private eleveService: EleveService,
    private anneeScolaireService: AnneeScolaireService,
    private paiementScolariteService: PaiementScolariteService,
    private authService: AuthService
  ) {}

  ngOnInit(): void {
    const role = this.authService.sessionValue?.role;
    this.peutEcrire = role === Role.ADMINISTRATEUR || role === Role.SECRETARIAT;

    this.anneeScolaireService.findAll().subscribe({
      next: (annees) => (this.annees = annees),
    });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireId = annee.id;
        if (this.eleveSelectionne) this.charger();
      },
    });
  }

  get total(): number {
    return this.paiements.reduce((somme, p) => somme + p.montant, 0);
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

  enregistrer(): void {
    if (!this.eleveSelectionne || !this.anneeScolaireId || !this.nouveauMontant) return;
    this.enregistrementEnCours = true;
    this.paiementScolariteService
      .enregistrer({
        eleveId: this.eleveSelectionne.id,
        anneeScolaireId: this.anneeScolaireId,
        type: this.nouveauType,
        montant: this.nouveauMontant,
        datePaiement: this.nouvelleDatePaiement,
        statut: this.nouveauStatut,
        numeroRecu: this.nouveauNumeroRecu.trim() || null,
      })
      .subscribe({
        next: () => {
          this.enregistrementEnCours = false;
          this.nouveauMontant = null;
          this.nouveauNumeroRecu = '';
          Swal.fire({ icon: 'success', title: 'Paiement enregistré' });
          this.charger();
        },
        error: (err) => {
          this.enregistrementEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.error?.message || "L'enregistrement du paiement a échoué." });
        },
      });
  }

  supprimer(paiement: PaiementScolariteDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Supprimer ce paiement ?',
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.paiementScolariteService.delete(paiement.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }
}
