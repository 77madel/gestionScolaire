import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { ChapitreDto, CoursDetailDto, CoursService, SupportDto, TypeSupport } from '@core';

@Component({
  selector: 'app-cours-detail',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './cours-detail.component.html',
  styleUrls: ['./cours-detail.component.scss'],
})
export class CoursDetailComponent implements OnInit {
  readonly TypeSupport = TypeSupport;

  cours: CoursDetailDto | null = null;
  chargement = true;
  erreur = '';

  descriptionOuverte = false;
  racineOuverte = true;
  recherche = '';
  ordreDecroissant = false;

  /** IDs des chapitres actuellement dépliés. */
  chapitresOuverts = new Set<string>();

  /**
   * Arborescence affichée (triée/filtrée), recalculée uniquement sur action explicite - jamais
   * via un getter réévalué à chaque cycle de détection de changement : avec *ngFor (sans trackBy),
   * un getter qui reconstruit de nouveaux objets à chaque passage provoquerait la destruction/
   * recréation des nœuds DOM à chaque mousemove, et un clic réel (mousedown puis mouseup sur un
   * nœud entre-temps remplacé) ne serait alors jamais émis par le navigateur.
   */
  chapitresAffiches: ChapitreDto[] = [];

  constructor(private route: ActivatedRoute, private coursService: CoursService) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (!id) return;
    this.coursService.findDetail(id).subscribe({
      next: (cours) => {
        this.cours = cours;
        this.chargement = false;
        this.rafraichirAffichage();
      },
      error: (err) => {
        this.erreur = err?.status === 403
          ? "Vous n'êtes pas inscrit dans la classe de ce cours."
          : 'Impossible de charger ce cours.';
        this.chargement = false;
      },
    });
  }

  onRechercheChange(): void {
    this.rafraichirAffichage();
  }

  private rafraichirAffichage(): void {
    if (!this.cours) {
      this.chapitresAffiches = [];
      return;
    }
    const chapitres = this.recherche.trim() ? this.filtrer(this.cours.chapitres, this.recherche.trim().toLowerCase()) : this.cours.chapitres;
    this.chapitresAffiches = this.trier(chapitres);
  }

  private trier(chapitres: ChapitreDto[]): ChapitreDto[] {
    const tries = [...chapitres].sort((a, b) => this.ordreDecroissant ? b.ordre - a.ordre : a.ordre - b.ordre);
    return tries.map((ch) => ({ ...ch, sousChapitres: this.trier(ch.sousChapitres) }));
  }

  private filtrer(chapitres: ChapitreDto[], terme: string): ChapitreDto[] {
    const resultat: ChapitreDto[] = [];
    for (const ch of chapitres) {
      const sousChapitresFiltres = this.filtrer(ch.sousChapitres, terme);
      const supportsFiltres = ch.supports.filter((s) => s.titre.toLowerCase().includes(terme));
      const titreCorrespond = ch.titre.toLowerCase().includes(terme);
      if (titreCorrespond || sousChapitresFiltres.length || supportsFiltres.length) {
        resultat.push({
          ...ch,
          sousChapitres: sousChapitresFiltres,
          supports: titreCorrespond ? ch.supports : supportsFiltres,
        });
        // Un chapitre qui correspond à la recherche (directement ou via un enfant) est déplié automatiquement.
        this.chapitresOuverts.add(ch.id);
      }
    }
    return resultat;
  }

  basculerTri(): void {
    this.ordreDecroissant = !this.ordreDecroissant;
    this.rafraichirAffichage();
  }

  basculerRacine(): void {
    this.racineOuverte = !this.racineOuverte;
  }

  estOuvert(chapitreId: string): boolean {
    return this.chapitresOuverts.has(chapitreId);
  }

  basculerChapitre(chapitreId: string): void {
    if (this.chapitresOuverts.has(chapitreId)) {
      this.chapitresOuverts.delete(chapitreId);
    } else {
      this.chapitresOuverts.add(chapitreId);
    }
  }

  trackByChapitreId(_index: number, chapitre: ChapitreDto): string {
    return chapitre.id;
  }

  iconePourType(type: TypeSupport): string {
    switch (type) {
      case TypeSupport.PDF: return 'file-text';
      case TypeSupport.VIDEO: return 'video';
      case TypeSupport.LIEN: return 'link';
      case TypeSupport.EXERCICE: return 'edit-3';
      default: return 'file';
    }
  }

  voirSupport(support: SupportDto): void {
    this.coursService.voirSupport(support);
  }

  telechargerSupport(support: SupportDto): void {
    this.coursService.ouvrirSupport(support);
  }
}
