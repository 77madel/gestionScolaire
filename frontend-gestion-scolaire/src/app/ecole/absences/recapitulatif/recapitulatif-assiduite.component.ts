import { Component, OnInit } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import {
  AbsenceService,
  AnneeScolaireDto,
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  EleveDto,
  EleveService,
  LigneRecapitulatifAssiduiteDto,
  PeriodeDto,
  PeriodeService,
} from '@core';
import { OngletsAbsencesComponent } from '../onglets-absences.component';
import Swal from 'sweetalert2';

function formatDateISO(date: Date): string {
  return date.toISOString().substring(0, 10);
}

function premierJourMois(date: Date): string {
  return formatDateISO(new Date(date.getFullYear(), date.getMonth(), 1));
}

function dernierJourMois(date: Date): string {
  return formatDateISO(new Date(date.getFullYear(), date.getMonth() + 1, 0));
}

/** État récapitulatif d'assiduité par élève ou par classe, sur une période mensuelle/trimestrielle/annuelle - cf. ABS-07. */
@Component({
  selector: 'app-recapitulatif-assiduite',
  standalone: true,
  imports: [OngletsAbsencesComponent, FormsModule, RouterLink],
  templateUrl: './recapitulatif-assiduite.component.html',
})
export class RecapitulatifAssiduiteComponent implements OnInit {
  onglet: 'classe' | 'eleve' = 'classe';

  debut = premierJourMois(new Date());
  fin = dernierJourMois(new Date());

  anneeScolaire: AnneeScolaireDto | null = null;
  periodes: PeriodeDto[] = [];
  periodeSelectionneeId = '';

  classes: ClasseDto[] = [];
  classeId = '';

  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;

  lignes: LigneRecapitulatifAssiduiteDto[] = [];
  chargement = false;
  erreur = '';
  telechargementPdfEnCours = false;

  constructor(
    private absenceService: AbsenceService,
    private anneeScolaireService: AnneeScolaireService,
    private periodeService: PeriodeService,
    private classeService: ClasseService,
    private eleveService: EleveService
  ) {}

  ngOnInit(): void {
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaire = annee;
        this.periodeService.findByAnneeScolaire(annee.id).subscribe({ next: (p) => (this.periodes = p) });
        this.classeService.findByAnneeScolaire(annee.id, { size: 200 }).subscribe({
          next: (page) => (this.classes = page.content),
        });
      },
    });
  }

  changerOnglet(onglet: 'classe' | 'eleve'): void {
    this.onglet = onglet;
    this.lignes = [];
    this.erreur = '';
  }

  appliquerMoisEnCours(): void {
    this.debut = premierJourMois(new Date());
    this.fin = dernierJourMois(new Date());
    this.periodeSelectionneeId = '';
  }

  appliquerPeriode(): void {
    const periode = this.periodes.find((p) => p.id === this.periodeSelectionneeId);
    if (!periode) return;
    this.debut = periode.dateDebut;
    this.fin = periode.dateFin;
  }

  appliquerAnneeEnCours(): void {
    if (!this.anneeScolaire) return;
    this.debut = this.anneeScolaire.dateDebut;
    this.fin = this.anneeScolaire.dateFin;
    this.periodeSelectionneeId = '';
  }

  genererParClasse(): void {
    if (!this.classeId) {
      this.erreur = 'Veuillez sélectionner une classe.';
      return;
    }
    this.chargement = true;
    this.erreur = '';
    this.absenceService.recapitulatifClasse(this.classeId, this.debut, this.fin).subscribe({
      next: (lignes) => {
        this.lignes = lignes;
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = err?.message || "Impossible de générer l'état récapitulatif.";
        this.chargement = false;
      },
    });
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
    this.genererParEleve();
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
    this.lignes = [];
  }

  genererParEleve(): void {
    if (!this.eleveSelectionne) return;
    this.chargement = true;
    this.erreur = '';
    this.absenceService.recapitulatifEleve(this.eleveSelectionne.id, this.debut, this.fin).subscribe({
      next: (ligne) => {
        this.lignes = [ligne];
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = err?.message || "Impossible de générer l'état récapitulatif.";
        this.chargement = false;
      },
    });
  }

  telechargerPdf(): void {
    const pdf$ =
      this.onglet === 'classe'
        ? this.absenceService.recapitulatifClassePdf(this.classeId, this.debut, this.fin)
        : this.eleveSelectionne
          ? this.absenceService.recapitulatifElevePdf(this.eleveSelectionne.id, this.debut, this.fin)
          : null;
    if (!pdf$) return;

    this.telechargementPdfEnCours = true;
    pdf$.subscribe({
      next: (blob) => {
        this.telechargementPdfEnCours = false;
        const url = window.URL.createObjectURL(blob);
        const lien = document.createElement('a');
        lien.href = url;
        lien.download = `etat-assiduite-${this.onglet}-${this.debut}-${this.fin}.pdf`;
        lien.click();
        window.URL.revokeObjectURL(url);
      },
      error: () => {
        this.telechargementPdfEnCours = false;
        Swal.fire({ icon: 'error', title: 'Erreur', text: 'Impossible de générer le PDF.' });
      },
    });
  }
}
