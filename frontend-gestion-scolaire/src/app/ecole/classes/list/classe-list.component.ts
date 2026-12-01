import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AnneeScolaireService, ClasseService, ClasseDto, NiveauService, NiveauDto, FiliereService, FiliereDto, ExportService } from '@core';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-classe-list',
  standalone: true,
  imports: [CommonModule, RouterLink, FeatherModule],
  templateUrl: './classe-list.component.html',
  styleUrls: ['./classe-list.component.scss'],
})
export class ClasseListComponent implements OnInit {
  classes: ClasseDto[] = [];
  niveaux: NiveauDto[] = [];
  filieres: FiliereDto[] = [];
  chargement = true;
  erreur = '';
  anneeLibelle = '';
  private anneeScolaireId = '';

  constructor(
    private anneeScolaireService: AnneeScolaireService,
    private classeService: ClasseService,
    private niveauService: NiveauService,
    private filiereService: FiliereService,
    private exportService: ExportService
  ) {}

  ngOnInit(): void {
    this.niveauService.findAll().subscribe({ next: (n) => (this.niveaux = n) });
    this.filiereService.findAll().subscribe({ next: (f) => (this.filieres = f) });

    this.anneeScolaireService.findActive().subscribe({
      next: (annee) => {
        this.anneeLibelle = annee.libelle;
        this.anneeScolaireId = annee.id;
        this.charger();
      },
      error: () => {
        this.chargement = false;
        this.erreur = "Aucune année scolaire active n'est configurée côté serveur.";
      },
    });
  }

  charger(): void {
    this.chargement = true;
    this.classeService.findByAnneeScolaire(this.anneeScolaireId, { size: 100 }).subscribe({
      next: (page) => {
        this.classes = page.content;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger la liste des classes.';
        this.chargement = false;
      },
    });
  }

  libelleNiveau(niveauId: string): string {
    return this.niveaux.find((n) => n.id === niveauId)?.libelle ?? '-';
  }

  libelleFiliere(filiereId: string | null): string {
    if (!filiereId) return '-';
    return this.filieres.find((f) => f.id === filiereId)?.libelle ?? '-';
  }

  /** Édite la liste nominative de cette classe (PDF) - cf. CLS-08. */
  imprimerListe(classe: ClasseDto): void {
    this.exportService.exporterPdf({ classeId: classe.id });
  }

  supprimer(classe: ClasseDto): void {
    Swal.fire({
      icon: 'warning',
      title: `Supprimer la classe ${classe.nom} ?`,
      showCancelButton: true,
      confirmButtonText: 'Supprimer',
      cancelButtonText: 'Annuler',
      confirmButtonColor: '#d9534f',
    }).then((result) => {
      if (!result.isConfirmed) return;
      this.classeService.delete(classe.id).subscribe({
        next: () => this.charger(),
        error: () => Swal.fire({ icon: 'error', title: 'Erreur', text: 'La suppression a échoué (la classe a peut-être des élèves ou cours liés).' }),
      });
    });
  }
}
