import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireService,
  EnseignantService,
  EnseignantDto,
  ClasseService,
  ClasseDto,
  MatiereService,
  MatiereDto,
  AffectationEnseignantService,
  AffectationEnseignantDto,
  ExportService,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-affectation-enseignant-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './affectation-enseignant-list.component.html',
  styleUrls: ['./affectation-enseignant-list.component.scss'],
})
export class AffectationEnseignantListComponent implements OnInit {
  ongletActif: 'par-enseignant' | 'par-classe' = 'par-enseignant';

  anneeScolaireActiveId = '';
  anneeLibelle = '';
  classes: ClasseDto[] = [];
  matieres: MatiereDto[] = [];
  erreur = '';

  // --- Par enseignant (ajout/retrait d'affectations) ---
  rechercheEnseignant = '';
  resultatsEnseignants: EnseignantDto[] = [];
  enseignantSelectionne: EnseignantDto | null = null;
  affectationsEnseignant: AffectationEnseignantDto[] = [];
  chargementAffectations = false;

  nouvelleClasseId = '';
  nouvelleMatiereId = '';
  nouveauVolumeHoraire = 1;
  enregistrementEnCours = false;

  // --- Par classe (consultation) ---
  classeFiltre = '';
  affectationsClasse: AffectationEnseignantDto[] = [];
  chargementAffectationsClasse = false;
  enseignantsParId: Record<string, EnseignantDto> = {};

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private enseignantService: EnseignantService,
    private classeService: ClasseService,
    private matiereService: MatiereService,
    private affectationEnseignantService: AffectationEnseignantService,
    private exportService: ExportService
  ) {}

  ngOnInit(): void {
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireActiveId = annee.id;
        this.anneeLibelle = annee.libelle;
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (p) => (this.classes = p.content) });
      },
      error: () => (this.erreur = "Aucune année scolaire active n'est configurée côté serveur."),
    });
    this.matiereService.findAll().subscribe({ next: (m) => (this.matieres = m) });
  }

  verOnglet(onglet: 'par-enseignant' | 'par-classe'): void {
    this.ongletActif = onglet;
  }

  nomClasse(classeId: string): string {
    return this.classes.find((c) => c.id === classeId)?.nom ?? '...';
  }

  libelleMatiere(matiereId: string): string {
    return this.matieres.find((m) => m.id === matiereId)?.libelle ?? '...';
  }

  get totalVolumeHoraire(): number {
    return this.affectationsEnseignant.reduce((somme, a) => somme + a.volumeHoraire, 0);
  }

  get depasseLaCharge(): boolean {
    const max = this.enseignantSelectionne?.volumeHoraireMax;
    return max != null && this.totalVolumeHoraire > max;
  }

  /** Édite la fiche de charge horaire de l'enseignant (PDF) - cf. CLS-08. */
  imprimerFicheCharge(): void {
    if (!this.enseignantSelectionne) return;
    const nomFichier = `fiche-charge-${this.enseignantSelectionne.matriculeEnseignant}.pdf`;
    this.exportService.exporterFicheChargeEnseignant(this.enseignantSelectionne.id, nomFichier);
  }

  // ---------- Par enseignant ----------

  rechercherEnseignant(): void {
    if (!this.rechercheEnseignant.trim()) {
      this.resultatsEnseignants = [];
      return;
    }
    this.enseignantService.findAll({ q: this.rechercheEnseignant, size: 10 }).subscribe({
      next: (page) => (this.resultatsEnseignants = page.content),
    });
  }

  selectionnerEnseignant(enseignant: EnseignantDto): void {
    this.enseignantSelectionne = enseignant;
    this.resultatsEnseignants = [];
    this.rechercheEnseignant = '';
    this.chargerAffectationsEnseignant();
  }

  changerEnseignant(): void {
    this.enseignantSelectionne = null;
    this.affectationsEnseignant = [];
  }

  chargerAffectationsEnseignant(): void {
    if (!this.enseignantSelectionne || !this.anneeScolaireActiveId) return;
    this.chargementAffectations = true;
    this.affectationEnseignantService.findByEnseignant(this.enseignantSelectionne.id, this.anneeScolaireActiveId).subscribe({
      next: (affectations) => {
        this.affectationsEnseignant = affectations;
        this.chargementAffectations = false;
      },
      error: () => {
        this.erreur = "Impossible de charger les affectations de l'enseignant.";
        this.chargementAffectations = false;
      },
    });
  }

  ajouterAffectation(): void {
    if (!this.enseignantSelectionne || !this.nouvelleClasseId || !this.nouvelleMatiereId) return;
    if (!this.nouveauVolumeHoraire || this.nouveauVolumeHoraire <= 0) {
      Swal.fire({ icon: 'warning', title: 'Volume horaire invalide', text: 'Le volume horaire doit être supérieur à 0.' });
      return;
    }
    this.enregistrementEnCours = true;
    this.affectationEnseignantService
      .affecter({
        enseignantId: this.enseignantSelectionne.id,
        classeId: this.nouvelleClasseId,
        matiereId: this.nouvelleMatiereId,
        anneeScolaireId: this.anneeScolaireActiveId,
        volumeHoraire: this.nouveauVolumeHoraire,
      })
      .subscribe({
        next: () => {
          this.enregistrementEnCours = false;
          this.nouvelleClasseId = '';
          this.nouvelleMatiereId = '';
          this.nouveauVolumeHoraire = 1;
          this.chargerAffectationsEnseignant();
          Swal.fire({ icon: 'success', title: 'Affectation ajoutée', timer: 1500, showConfirmButton: false });
        },
        error: (err) => {
          this.enregistrementEnCours = false;
          Swal.fire({ icon: 'error', title: 'Erreur', text: err?.message || "L'affectation a échoué." });
        },
      });
  }

  supprimerAffectation(affectation: AffectationEnseignantDto): void {
    Swal.fire({
      icon: 'warning',
      title: 'Retirer cette affectation ?',
      showCancelButton: true,
      confirmButtonText: 'Retirer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.affectationEnseignantService.delete(affectation.id).subscribe({
        next: () => this.chargerAffectationsEnseignant(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué.' }),
      });
    });
  }

  // ---------- Par classe (consultation) ----------

  changerClasseFiltre(): void {
    if (!this.classeFiltre || !this.anneeScolaireActiveId) {
      this.affectationsClasse = [];
      return;
    }
    this.chargementAffectationsClasse = true;
    this.affectationEnseignantService.findByClasse(this.classeFiltre, this.anneeScolaireActiveId).subscribe({
      next: (affectations) => {
        this.affectationsClasse = affectations;
        this.chargementAffectationsClasse = false;
        this.chargerEnseignantsManquants();
      },
      error: () => {
        this.erreur = 'Impossible de charger les affectations de cette classe.';
        this.chargementAffectationsClasse = false;
      },
    });
  }

  private chargerEnseignantsManquants(): void {
    const idsAcharger = [...new Set(this.affectationsClasse.map((a) => a.enseignantId))].filter(
      (id) => !this.enseignantsParId[id]
    );
    idsAcharger.forEach((id) => {
      this.enseignantService.findById(id).subscribe({ next: (e) => (this.enseignantsParId[id] = e) });
    });
  }

  nomEnseignant(enseignantId: string): string {
    const enseignant = this.enseignantsParId[enseignantId];
    return enseignant ? `${enseignant.prenom} ${enseignant.nom}` : '...';
  }

  initiales(prenom?: string, nom?: string): string {
    return `${prenom?.[0] ?? ''}${nom?.[0] ?? ''}`.toUpperCase();
  }

  initialesEnseignant(enseignantId: string): string {
    const enseignant = this.enseignantsParId[enseignantId];
    return enseignant ? this.initiales(enseignant.prenom, enseignant.nom) : '...';
  }
}
