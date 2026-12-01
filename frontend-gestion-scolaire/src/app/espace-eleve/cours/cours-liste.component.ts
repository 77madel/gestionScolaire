import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { Subject } from 'rxjs';
import { debounceTime } from 'rxjs/operators';
import { CoursService, CoursListeDto } from '@core';

type Tri = 'recent' | 'titre';

/** Espace élève "Mes cours" - liste des cours de la classe de l'élève connecté, façon e-learning. */
@Component({
  selector: 'app-cours-liste',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, FeatherModule],
  templateUrl: './cours-liste.component.html',
  styleUrls: ['./cours-liste.component.scss'],
})
export class CoursListeComponent implements OnInit {
  modeAffichage: 'grille' | 'liste' = 'grille';
  recherche = '';
  tri: Tri = 'recent';

  cours: CoursListeDto[] = [];
  chargement = true;
  erreur = '';

  private rechercheSubject = new Subject<void>();

  constructor(private coursService: CoursService, private router: Router) {}

  ngOnInit(): void {
    this.rechercheSubject.pipe(debounceTime(300)).subscribe(() => this.charger());
    this.charger();
  }

  onRechercheChange(): void {
    this.rechercheSubject.next();
  }

  changerTri(tri: Tri): void {
    this.tri = tri;
    this.charger();
  }

  private charger(): void {
    this.chargement = true;
    this.erreur = '';
    const sort = this.tri === 'titre' ? 'titre,asc' : 'dateCreation,desc';
    this.coursService.findMesCours({ q: this.recherche || undefined, sort, size: 50 }).subscribe({
      next: (page) => {
        this.cours = page.content;
        this.chargement = false;
      },
      error: () => {
        this.erreur = 'Impossible de charger vos cours.';
        this.chargement = false;
      },
    });
  }

  ouvrirCours(cours: CoursListeDto): void {
    this.router.navigate(['/espace-eleve/cours', cours.id]);
  }

  initiales(nomComplet: string): string {
    return nomComplet
      .split(' ')
      .filter((partie) => partie.length > 0)
      .map((partie) => partie[0].toUpperCase())
      .slice(0, 2)
      .join('');
  }
}
