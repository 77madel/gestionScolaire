import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { EleveService, EleveDto, SortieEleveService, SortieEleveDto, MotifSortie } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-sortie-eleve-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './sortie-eleve-list.component.html',
  styleUrls: ['./sortie-eleve-list.component.scss'],
})
export class SortieEleveListComponent {
  rechercheEleve = '';
  resultatsEleves: EleveDto[] = [];
  eleveSelectionne: EleveDto | null = null;
  rechercheEnCours = false;

  chargementSortie = false;
  sortie: SortieEleveDto | null = null;
  aucuneSortie = false;

  motif: MotifSortie = 'DIPLOME';
  readonly aujourdHui = new Date().toISOString().substring(0, 10);
  dateSortie = new Date().toISOString().substring(0, 10);
  fichier: File | null = null;
  enregistrementEnCours = false;
  erreur = '';

  constructor(private eleveService: EleveService, private sortieEleveService: SortieEleveService) {}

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
    this.charger();
  }

  changerEleve(): void {
    this.eleveSelectionne = null;
    this.sortie = null;
    this.aucuneSortie = false;
    this.erreur = '';
  }

  charger(): void {
    if (!this.eleveSelectionne) return;
    this.chargementSortie = true;
    this.erreur = '';
    this.aucuneSortie = false;
    this.sortieEleveService.findByEleve(this.eleveSelectionne.id).subscribe({
      next: (sortie) => {
        this.sortie = sortie;
        this.chargementSortie = false;
      },
      error: () => {
        this.sortie = null;
        this.aucuneSortie = true;
        this.chargementSortie = false;
      },
    });
  }

  fichierSelectionne(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.fichier = input.files?.[0] ?? null;
  }

  enregistrer(): void {
    if (!this.eleveSelectionne) return;
    if (this.dateSortie > this.aujourdHui) {
      this.erreur = 'La date de sortie ne peut pas être dans le futur.';
      return;
    }
    if (this.dateSortie < this.eleveSelectionne.dateInscriptionInitiale) {
      Swal.fire({
        icon: 'warning',
        title: "Date antérieure à l'inscription",
        text: `La date de sortie saisie (${this.formaterDate(this.dateSortie)}) est antérieure à la date d'inscription de l'élève (${this.formaterDate(this.eleveSelectionne.dateInscriptionInitiale)}). Confirmer quand même ?`,
        showCancelButton: true,
        confirmButtonText: 'Confirmer',
        cancelButtonText: 'Annuler',
      }).then((result) => {
        if (result.isConfirmed) {
          this.poursuivreEnregistrement();
        }
      });
      return;
    }
    this.poursuivreEnregistrement();
  }

  private formaterDate(dateIso: string): string {
    const [annee, mois, jour] = dateIso.split('-');
    return `${jour}/${mois}/${annee}`;
  }

  private poursuivreEnregistrement(): void {
    if (!this.eleveSelectionne) return;
    this.enregistrementEnCours = true;
    this.erreur = '';
    this.sortieEleveService
      .enregistrer({ eleveId: this.eleveSelectionne.id, motif: this.motif, dateSortie: this.dateSortie })
      .subscribe({
        next: (sortie) => {
          if (this.fichier) {
            this.sortieEleveService.uploaderDocument(sortie.id, this.fichier).subscribe({
              next: (s) => {
                this.sortie = s;
                this.aucuneSortie = false;
                this.enregistrementEnCours = false;
                Swal.fire({ icon: 'success', title: 'Sortie enregistrée' });
              },
              error: (err) => {
                this.sortie = sortie;
                this.aucuneSortie = false;
                this.enregistrementEnCours = false;
                Swal.fire({
                  icon: 'warning',
                  title: 'Sortie enregistrée',
                  text: err?.message || "Le document justificatif n'a pas pu être joint.",
                });
              },
            });
          } else {
            this.sortie = sortie;
            this.aucuneSortie = false;
            this.enregistrementEnCours = false;
            Swal.fire({ icon: 'success', title: 'Sortie enregistrée' });
          }
        },
        error: (err) => {
          this.enregistrementEnCours = false;
          this.erreur = err?.message || "L'enregistrement de la sortie a échoué.";
        },
      });
  }

  voirDocument(): void {
    if (!this.sortie) return;
    this.sortieEleveService.obtenirDocument(this.sortie.id).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        Swal.fire({
          title: 'Document justificatif',
          html: `<iframe src="${url}" style="width:100%;height:65vh;border:0"></iframe>`,
          width: 640,
          confirmButtonText: 'Fermer',
          didClose: () => window.URL.revokeObjectURL(url),
        });
      },
      error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: "Aucun document n'a été joint à cette sortie." }),
    });
  }

  initiales(eleve: EleveDto): string {
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  libelleMotif(motif: MotifSortie): string {
    switch (motif) {
      case 'DIPLOME': return 'Fin de cursus / diplômé';
      case 'DEMISSION': return 'Démission';
      case 'TRANSFERT': return 'Transfert vers un autre établissement';
      case 'EXCLUSION': return 'Exclusion';
      case 'ORIENTE_LYCEE': return 'Admis au DEF, orienté vers le lycée';
      case 'NON_ADMIS': return "Non admis à l'examen";
    }
  }
}
