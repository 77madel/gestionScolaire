import { NgTemplateOutlet } from '@angular/common';
import { Component, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { FeatherModule } from 'angular-feather';
import { AuthService } from '../../core/service/auth.service';
import { DroitsService } from '../droits/droits.service';
import { ongletOuvert } from '../menu-universite';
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

interface Tache {
  lien: string[];
  filtre?: { formation: string };
  debut?: string | number;
  texte: string;
  bouton: string;
}

/** Accueil de l'espace université : chiffres clés et ce qu'il reste à faire avant l'ouverture. */
@Component({
  selector: 'app-tableau-de-bord-universite',
  imports: [NgTemplateOutlet, RouterLink, FeatherModule],
  templateUrl: './tableau-de-bord-universite.component.html',
  styleUrls: ['../universite.scss'],
})
export class TableauDeBordUniversiteComponent implements OnInit {
  donnees: TableauBordUniversiteDto | null = null;
  cartes: Carte[] = [];
  taches: Tache[] = [];
  erreur = '';
  readonly diplomes = LIBELLES_DIPLOME;

  constructor(readonly universite: UniversiteService, readonly droits: DroitsService, private auth: AuthService) {}

  ngOnInit(): void {
    this.universite.tableauBord().subscribe({
      next: (d) => {
        this.donnees = d;
        this.taches = this.aFaire(d);
        this.cartes = [
          { titre: 'Étudiants actifs', valeur: d.etudiantsActifs, icone: 'users', couleur: '#2e7d32', fond: '#e6f4ea', lien: '/universite/etudiants' },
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

  /** Un lien ne mène qu'à un écran que le compte a dans son menu. */
  ouvert(chemin: string): boolean {
    return ongletOuvert(chemin, this.auth.sessionValue?.role, (d) => this.droits.peut(d));
  }

  /** Ce qui attend le compte, dans les seuls écrans de son menu. */
  private aFaire(d: TableauBordUniversiteDto): Tache[] {
    const taches: (Tache | false)[] = [
      !d.facultes && { ecran: '/universite/structure', texte: 'Créer la première faculté, institut ou école', bouton: 'Commencer' },
      !!d.facultes && !d.formations && { ecran: '/universite/formations', texte: 'Créer la première formation', bouton: 'Continuer' },
      !d.anneeAcademique && { ecran: '/universite/annees', texte: 'Ouvrir une année académique', bouton: 'Ouvrir' },
      !!d.candidaturesAExaminer && { ecran: '/universite/admissions', debut: d.candidaturesAExaminer, texte: 'candidature(s) à examiner', bouton: 'Voir' },
      !!d.inscriptionsEnAttente && { ecran: '/universite/inscriptions', debut: d.inscriptionsEnAttente, texte: 'inscription(s) à valider', bouton: 'Voir' },
      !!d.cartesAImprimer && { ecran: '/universite/cartes', debut: d.cartesAImprimer, texte: "carte(s) d'étudiant à imprimer", bouton: 'Voir' },
      ...d.maquettesAValider.map((m) => ({
        ecran: '/universite/maquettes', detail: m.id, debut: m.formationIntitule, texte: `: maquette à valider, version ${m.version} (${m.promotion})`, bouton: 'Voir',
      })),
      ...this.formationsSansMaquette.map((f) => ({
        ecran: '/universite/maquettes', filtre: { formation: f.id as string }, debut: f.intitule, texte: "n'a pas encore de maquette validée", bouton: 'Maquettes',
      })),
    ].map((t) => t && { ...t, lien: 'detail' in t ? [t.ecran, t.detail as string] : [t.ecran] });
    return taches.filter((t): t is Tache => !!t && this.ouvert(t.lien[0]));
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
