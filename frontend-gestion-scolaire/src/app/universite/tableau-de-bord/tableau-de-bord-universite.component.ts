import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { UniversiteService } from '../universite.service';
import { FormationDto, LIBELLES_DIPLOME, TableauBordUniversiteDto } from '../universite.model';

interface Carte {
  titre: string;
  valeur: number;
  icone: string;
  couleur: string;
  fond: string;
  lien: string;
}

/** Accueil de l'espace université : chiffres clés et ce qu'il reste à faire avant l'ouverture. */
@Component({
  selector: 'app-tableau-de-bord-universite',
  imports: [RouterLink, FeatherModule],
  templateUrl: './tableau-de-bord-universite.component.html',
  styleUrls: ['../universite.scss'],
})
export class TableauDeBordUniversiteComponent implements OnInit {
  donnees: TableauBordUniversiteDto | null = null;
  cartes: Carte[] = [];
  erreur = '';
  readonly diplomes = LIBELLES_DIPLOME;

  constructor(readonly universite: UniversiteService) {}

  ngOnInit(): void {
    this.universite.tableauBord().subscribe({
      next: (d) => {
        this.donnees = d;
        this.cartes = [
          { titre: 'Étudiants actifs', valeur: d.etudiantsActifs, icone: 'users', couleur: '#2e7d32', fond: '#e6f4ea', lien: '/ecole/eleves' },
          { titre: 'Enseignants', valeur: d.enseignants, icone: 'user-check', couleur: '#b26a00', fond: '#fff4e5', lien: '/ecole/enseignants' },
          { titre: 'Facultés, instituts et écoles', valeur: d.facultes, icone: 'briefcase', couleur: '#6a1b9a', fond: '#f3e8fb', lien: '/universite/structure' },
          { titre: 'Départements', valeur: d.departements, icone: 'git-branch', couleur: '#00838f', fond: '#e0f5f7', lien: '/universite/structure' },
          { titre: 'Formations', valeur: d.formations, icone: 'award', couleur: '#3f8cff', fond: '#e8f1ff', lien: '/universite/formations' },
          { titre: 'Maquettes validées', valeur: d.maquettesValidees, icone: 'layers', couleur: '#2c3a55', fond: '#e9ecf3', lien: '/universite/maquettes' },
        ];
      },
      error: (e: Error) => (this.erreur = e.message),
    });
  }

  /** Une formation dont la maquette attend déjà la validation n'est pas signalée deux fois. */
  get formationsSansMaquette(): FormationDto[] {
    const soumises = this.donnees?.maquettesAValider.map((m) => m.formationId) ?? [];
    return this.donnees?.formationsSansMaquetteValidee.filter((f) => !soumises.includes(f.id as string)) ?? [];
  }

  part(nombre: number): number {
    return this.donnees?.formations ? (100 * nombre) / this.donnees.formations : 0;
  }
}
