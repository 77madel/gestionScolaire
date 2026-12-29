import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import {
  AnneeScolaireService,
  ClasseDto,
  ClasseService,
  EleveDto,
  EleveService,
  ExportElevesFiltres,
  ExportService,
  naissance,
  NiveauDto,
  NiveauService,
  SiDroitEcoleDirective,
  StatutDossier,
  STATUTS_DOSSIER,
  StatutScolarite,
} from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-eleve-list',
  standalone: true,
  imports: [SiDroitEcoleDirective, CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './eleve-list.component.html',
  styleUrls: ['./eleve-list.component.scss'],
})
export class EleveListComponent implements OnInit {
  eleves: EleveDto[] = [];
  chargement = true;
  erreur = '';

  page = 0;
  taille = 10;
  totalPages = 0;
  totalElements = 0;

  recherche = '';
  statutFiltre: StatutScolarite | '' = '';
  readonly StatutScolarite = StatutScolarite;

  // --- Export (PDF/Excel) de la liste des élèves inscrits, filtrable classe/niveau/statut ---
  niveaux: NiveauDto[] = [];
  classes: ClasseDto[] = [];
  exportNiveauId = '';
  exportClasseId = '';
  exportStatut: StatutScolarite | '' = '';
  exportSexe: 'M' | 'F' | '' = '';
  exportDossier: StatutDossier | '' = '';
  readonly dossiers = [StatutDossier.VALIDE, StatutDossier.PROVISOIRE, StatutDossier.EN_ATTENTE, StatutDossier.INCOMPLET, StatutDossier.A_CORRIGER, StatutDossier.REJETE];
  readonly statutsDossier = STATUTS_DOSSIER;
  readonly naissance = naissance;
  private anneeScolaireActiveId = '';

  constructor(
    private eleveService: EleveService,
    private anneeScolaireService: AnneeScolaireService,
    private niveauService: NiveauService,
    private classeService: ClasseService,
    private exportService: ExportService
  ) {}

  ngOnInit(): void {
    this.charger();
    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n) });
    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeScolaireActiveId = annee.id;
        this.classeService.findByAnneeScolaire(annee.id, { size: 100 }).subscribe({ next: (page) => (this.classes = page.content) });
      },
    });
  }

  get classesPourExport(): ClasseDto[] {
    return this.exportNiveauId ? this.classes.filter((c) => c.niveauId === this.exportNiveauId) : this.classes;
  }

  private get filtres(): ExportElevesFiltres {
    return {
      classeId: this.exportClasseId || undefined,
      niveauId: this.exportNiveauId || undefined,
      statut: this.exportStatut || undefined,
      sexe: this.exportSexe || undefined,
      dossier: this.exportDossier || undefined,
    };
  }

  exporterPdf(): void {
    this.exportService.exporterPdf(this.filtres);
  }

  exporterExcel(): void {
    this.exportService.exporterExcel(this.filtres);
  }

  charger(): void {
    this.chargement = true;
    this.eleveService
      .findAll({
        page: this.page,
        size: this.taille,
        q: this.recherche || undefined,
        statut: (this.statutFiltre || undefined) as StatutScolarite | undefined,
      })
      .subscribe({
        next: (page) => {
          this.eleves = page.content;
          this.totalPages = page.totalPages;
          this.totalElements = page.totalElements;
          this.chargement = false;
        },
        error: () => {
          this.erreur = 'Impossible de charger les élèves.';
          this.chargement = false;
        },
      });
  }

  rechercher(): void {
    this.page = 0;
    this.charger();
  }

  pagePrecedente(): void {
    if (this.page > 0) {
      this.page--;
      this.charger();
    }
  }

  pageSuivante(): void {
    if (this.page + 1 < this.totalPages) {
      this.page++;
      this.charger();
    }
  }

  initiales(eleve: EleveDto): string {
    return `${eleve.prenom?.[0] ?? ''}${eleve.nom?.[0] ?? ''}`.toUpperCase();
  }

  supprimer(eleve: EleveDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer ${eleve.prenom} ${eleve.nom} (${eleve.matricule}) ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.eleveService.delete(eleve.id).subscribe({
        next: () => this.charger(),
        error: () =>
          Swal.fire({
            icon: 'error',
            title: 'Erreur',
            text: 'Impossible de supprimer cet élève.',
          }),
      });
    });
  }
}
